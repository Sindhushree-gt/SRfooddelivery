package com.srFoodDelivery.Controller.api;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.srFoodDelivery.model.Order;
import com.srFoodDelivery.security.CustomUserDetails;
import com.srFoodDelivery.service.OrderService;

@RestController
@RequestMapping("/api/orders")
public class OrderApiController {

    private final OrderService orderService;

    public OrderApiController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping("/my-orders")
    public List<Order> getMyOrders(@AuthenticationPrincipal CustomUserDetails principal) {
        return orderService.getOrderHistory(principal.getUser());
    }

    @GetMapping("/{id}")
    public Order getOrder(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails principal) {
        Order order = orderService.getOrder(id);
        if (!order.getUser().getId().equals(principal.getUser().getId())) {
            throw new SecurityException("Access denied");
        }
        return order;
    }

    @GetMapping("/{id}/track")
    public Order trackOrder(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails principal) {
        Order order = orderService.getOrder(id);
        if (!order.getUser().getId().equals(principal.getUser().getId())) {
            throw new SecurityException("Access denied");
        }
        return order;
    }
}

