package com.ecommerce.orderservice.service;

import com.ecommerce.orderservice.dto.OrderRequestDTO;
import com.ecommerce.orderservice.dto.OrderResponseDTO;
import com.ecommerce.orderservice.dto.ProductDTO;
import com.ecommerce.orderservice.entity.Order;
import com.ecommerce.orderservice.exception.ResourceNotFoundException;
import com.ecommerce.orderservice.exception.ServiceUnavailableException;
import com.ecommerce.orderservice.repository.OrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class OrderServiceImpl implements OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderServiceImpl.class);
    private static final String PRODUCT_SERVICE_NAME = "PRODUCT-SERVICE";

    private final OrderRepository orderRepository;
    private final DiscoveryClient discoveryClient;
    private final RestTemplate restTemplate;

    public OrderServiceImpl(OrderRepository orderRepository,
                            DiscoveryClient discoveryClient,
                            RestTemplate restTemplate) {
        this.orderRepository = orderRepository;
        this.discoveryClient = discoveryClient;
        this.restTemplate = restTemplate;
    }

    @Override
    public OrderResponseDTO createOrder(OrderRequestDTO request) {
        if (request.getQuantity() == null || request.getQuantity() <= 0) {
            throw new IllegalArgumentException("Quantity must be greater than 0");
        }
        if (request.getCustomerId() == null || request.getProductId() == null) {
            throw new IllegalArgumentException("customerId and productId are required");
        }

        ProductDTO product = fetchProductFromDiscovery(request.getProductId());
        BigDecimal totalAmount = product.getPrice().multiply(BigDecimal.valueOf(request.getQuantity()));

        Order order = new Order();
        order.setCustomerId(request.getCustomerId());
        order.setProductId(request.getProductId());
        order.setOrderDate(LocalDateTime.now());
        order.setTotalAmount(totalAmount);

        Order saved = orderRepository.save(order);
        return toResponseDTO(saved);
    }

    @Override
    public OrderResponseDTO getById(Long id) {
        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + id));
        return toResponseDTO(order);
    }

    private ProductDTO fetchProductFromDiscovery(Long productId) {
        List<ServiceInstance> instances = discoveryClient.getInstances(PRODUCT_SERVICE_NAME);
        if (instances == null || instances.isEmpty()) {
            throw new ServiceUnavailableException(
                    "Service " + PRODUCT_SERVICE_NAME + " is currently unavailable. No active instances found in Eureka."
            );
        }

        ServiceInstance instance = instances.get(0);
        String url = instance.getUri().toString() + "/api/v1/products/" + productId;
        log.info("Discovered {} at {} -> calling {}", PRODUCT_SERVICE_NAME, instance.getUri(), url);

        try {
            ProductDTO product = restTemplate.getForObject(url, ProductDTO.class);
            if (product == null || product.getPrice() == null) {
                throw new ResourceNotFoundException("Product not found with id: " + productId);
            }
            return product;
        } catch (HttpClientErrorException.NotFound ex) {
            throw new ResourceNotFoundException("Product not found with id: " + productId);
        } catch (RestClientException ex) {
            throw new ServiceUnavailableException(
                    "Unable to reach " + PRODUCT_SERVICE_NAME + " at " + instance.getUri() + ": " + ex.getMessage()
            );
        }
    }

    private OrderResponseDTO toResponseDTO(Order order) {
        return new OrderResponseDTO(
                order.getId(),
                order.getCustomerId(),
                order.getProductId(),
                order.getOrderDate(),
                order.getTotalAmount()
        );
    }
}
