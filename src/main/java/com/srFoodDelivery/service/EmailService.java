package com.srFoodDelivery.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import com.srFoodDelivery.model.Order;
import com.srFoodDelivery.model.OrderStatus;
import com.srFoodDelivery.model.User;

@Service
public class EmailService {

    private static final Logger logger = LoggerFactory.getLogger(EmailService.class);
    
    private final JavaMailSender mailSender;
    
    @Value("${spring.mail.username:}")
    private String fromEmail;

    public EmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    public void sendOrderConfirmationEmail(User user, Order order) {
        try {
            logger.info("Sending order confirmation email to {} for order #{}", user.getEmail(), order.getId());
            
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromEmail.isEmpty() ? "noreply@srfooddelivery.com" : fromEmail);
            message.setTo(user.getEmail());
            message.setSubject("Order Confirmation - SR Food Delivery");
            message.setText(String.format(
                "Dear %s,\n\n" +
                "Your order #%d has been confirmed.\n\n" +
                "Order Details:\n" +
                "Total Amount: ₹%.2f\n" +
                "Delivery Address: %s\n" +
                "Status: %s\n\n" +
                "Thank you for your order!\n\n" +
                "Best regards,\n" +
                "SR Food Delivery Team",
                user.getFullName(),
                order.getId(),
                order.getTotalAmount().doubleValue(),
                order.getDeliveryAddress(),
                order.getStatus()
            ));
            
            mailSender.send(message);
            logger.info("Order confirmation email sent successfully to {}", user.getEmail());
        } catch (Exception e) {
            logger.error("Failed to send order confirmation email to {}: {}", user.getEmail(), e.getMessage(), e);
        }
    }

    public void sendOrderStatusUpdateEmail(User user, Order order) {
        try {
            logger.info("Sending order status update email to {} for order #{}", user.getEmail(), order.getId());
            
            String statusMessage = getStatusMessage(order.getStatus());
            
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromEmail.isEmpty() ? "noreply@srfooddelivery.com" : fromEmail);
            message.setTo(user.getEmail());
            message.setSubject("Order Status Update - SR Food Delivery");
            message.setText(String.format(
                "Dear %s,\n\n" +
                "Your order #%d status has been updated.\n\n" +
                "New Status: %s\n" +
                "Order Total: ₹%.2f\n" +
                "Delivery Address: %s\n\n" +
                "Thank you!\n\n" +
                "Best regards,\n" +
                "SR Food Delivery Team",
                user.getFullName(),
                order.getId(),
                statusMessage,
                order.getTotalAmount().doubleValue(),
                order.getDeliveryAddress()
            ));
            
            mailSender.send(message);
            logger.info("Order status update email sent successfully to {}", user.getEmail());
        } catch (Exception e) {
            logger.error("Failed to send order status update email to {}: {}", user.getEmail(), e.getMessage(), e);
        }
    }

    private String getStatusMessage(String status) {
        return switch (status) {
            case OrderStatus.CONFIRMED -> "Confirmed - Your order has been confirmed by the restaurant";
            case OrderStatus.PREPARING -> "Preparing - Your order is being prepared";
            case OrderStatus.OUT_FOR_DELIVERY -> "Out for Delivery - Your order is on the way";
            case OrderStatus.DELIVERED -> "Delivered - Your order has been delivered";
            case OrderStatus.CANCELLED -> "Cancelled - Your order has been cancelled";
            default -> status;
        };
    }
}

