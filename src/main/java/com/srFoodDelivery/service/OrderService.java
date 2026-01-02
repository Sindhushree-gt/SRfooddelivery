package com.srFoodDelivery.service;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.srFoodDelivery.model.Cart;
import com.srFoodDelivery.model.CartItem;
import com.srFoodDelivery.model.Order;
import com.srFoodDelivery.model.OrderItem;
import com.srFoodDelivery.model.OrderStatus;
import com.srFoodDelivery.model.User;
import com.srFoodDelivery.repository.OrderRepository;

@Service
@Transactional
public class OrderService {

    private final OrderRepository orderRepository;
    private final CartService cartService;
    private final EmailService emailService;

    public OrderService(OrderRepository orderRepository, CartService cartService, EmailService emailService) {
        this.orderRepository = orderRepository;
        this.cartService = cartService;
        this.emailService = emailService;
    }

    public Order placeOrder(User user, String deliveryAddress, String specialInstructions) {
        return placeOrder(user, deliveryAddress, specialInstructions, null, BigDecimal.ZERO, null);
    }

    public Order placeOrder(User user, String deliveryAddress, String specialInstructions, 
                           String deliveryLocation, BigDecimal discountAmount, String appliedCoupon) {
        Cart cart = cartService.findCart(user)
                .orElseThrow(() -> new IllegalStateException("Cart is empty"));

        if (cart.getItems().isEmpty()) {
            throw new IllegalStateException("Cart is empty");
        }
        if (cart.getRestaurant() == null && cart.getChefProfile() == null) {
            throw new IllegalStateException("Cart items are missing restaurant or chef context");
        }

        // Calculate final amount after discount
        BigDecimal cartTotal = cart.getTotalAmount();
        BigDecimal discount = discountAmount != null ? discountAmount : BigDecimal.ZERO;
        if (discount.compareTo(cartTotal) > 0) {
            discount = cartTotal; // Don't allow discount to exceed cart total
        }
        BigDecimal finalAmount = cartTotal.subtract(discount);

        Order order = new Order();
        order.setUser(user);
        order.setRestaurant(cart.getRestaurant());
        order.setChefProfile(cart.getChefProfile());
        order.setDeliveryAddress(deliveryAddress);
        order.setSpecialInstructions(specialInstructions);
        order.setStatus(OrderStatus.NEW);
        order.setTotalAmount(finalAmount);
        order.setDiscountAmount(discount);
        order.setAppliedCoupon(appliedCoupon);

        for (CartItem cartItem : cart.getItems()) {
            OrderItem orderItem = new OrderItem();
            orderItem.setOrder(order);
            if (cartItem.getMenuItem() != null) {
                orderItem.setMenuItemId(cartItem.getMenuItem().getId());
                orderItem.setItemName(cartItem.getMenuItem().getName());
            } else {
                orderItem.setItemName("Menu Item");
            }
            orderItem.setQuantity(cartItem.getQuantity());
            orderItem.setUnitPrice(cartItem.getUnitPrice());
            orderItem.setLineTotal(cartItem.getLineTotal());
            order.addItem(orderItem);
        }

        Order savedOrder = orderRepository.save(order);
        cartService.clearCart(cart);
        
        // Get the customer from the saved order (to ensure we have the correct user)
        User customer = savedOrder.getUser();
        if (customer == null) {
            customer = user; // Fallback to passed user if order user is null
        }
        
        // Send confirmation email to the customer
        emailService.sendOrderConfirmationEmail(customer, savedOrder);
        
        return savedOrder;
    }

    @Transactional(readOnly = true)
    public List<Order> getOrderHistory(User user) {
        return orderRepository.findByUserOrderByCreatedAtDesc(user);
    }

    public Order updateStatus(Long orderId, String status) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found"));
        order.setStatus(status);
        Order savedOrder = orderRepository.save(order);
        
        // Get the customer user from the order (ensure it's loaded)
        User customer = savedOrder.getUser();
        if (customer != null) {
            // Send status update email to the customer
            emailService.sendOrderStatusUpdateEmail(customer, savedOrder);
        }
        
        return savedOrder;
    }

    @Transactional(readOnly = true)
    public List<Order> getRestaurantOrders(com.srFoodDelivery.model.Restaurant restaurant) {
        return orderRepository.findByRestaurantOrderByCreatedAtDesc(restaurant);
    }

    @Transactional(readOnly = true)
    public List<Order> getChefOrders(com.srFoodDelivery.model.ChefProfile chefProfile) {
        return orderRepository.findByChefProfileOrderByCreatedAtDesc(chefProfile);
    }

    @Transactional(readOnly = true)
    public List<Order> getAllOrders() {
        return orderRepository.findAllByOrderByCreatedAtDesc();
    }

    @Transactional(readOnly = true)
    public Order getOrder(Long orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found"));
    }
}
