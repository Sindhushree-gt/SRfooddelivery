package com.srFoodDelivery.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.srFoodDelivery.model.Cart;
import com.srFoodDelivery.model.User;
import com.srFoodDelivery.repository.OrderRepository;

@Service
public class OfferService {

    private final OrderRepository orderRepository;

    public OfferService(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    public static class Offer {
        private String code;
        private String description;
        private BigDecimal discountAmount;
        private BigDecimal minCartValue;
        private boolean isNewUserOffer;

        public Offer(String code, String description, BigDecimal discountAmount, BigDecimal minCartValue, boolean isNewUserOffer) {
            this.code = code;
            this.description = description;
            this.discountAmount = discountAmount;
            this.minCartValue = minCartValue;
            this.isNewUserOffer = isNewUserOffer;
        }

        public String getCode() {
            return code;
        }

        public String getDescription() {
            return description;
        }

        public BigDecimal getDiscountAmount() {
            return discountAmount;
        }

        public BigDecimal getMinCartValue() {
            return minCartValue;
        }

        public boolean isNewUserOffer() {
            return isNewUserOffer;
        }
    }

    /**
     * Get all available offers for a user based on cart value and user status
     */
    public List<Offer> getAvailableOffers(User user, Cart cart) {
        List<Offer> offers = new ArrayList<>();
        BigDecimal cartValue = cart.getTotalAmount();

        // Check if user is new (has no previous orders)
        boolean isNewUser = isNewUser(user);

        // New user offer - Rs 200 off on first order
        if (isNewUser && cartValue.compareTo(BigDecimal.ZERO) > 0) {
            offers.add(new Offer("NEWUSER200", "Rs 200 off on your first order!", 
                    new BigDecimal("200"), BigDecimal.ZERO, true));
        }

        // Cart value based offers
        if (cartValue.compareTo(new BigDecimal("1000")) >= 0) {
            offers.add(new Offer("SAVE200", "Rs 200 off on orders above Rs 1000", 
                    new BigDecimal("200"), new BigDecimal("1000"), false));
        } else if (cartValue.compareTo(new BigDecimal("500")) >= 0) {
            offers.add(new Offer("SAVE100", "Rs 100 off on orders above Rs 500", 
                    new BigDecimal("100"), new BigDecimal("500"), false));
        }

        return offers;
    }

    /**
     * Get the best applicable offer (highest discount)
     */
    public Offer getBestOffer(User user, Cart cart) {
        List<Offer> offers = getAvailableOffers(user, cart);
        if (offers.isEmpty()) {
            return null;
        }
        
        // Return the offer with highest discount
        return offers.stream()
                .max((o1, o2) -> o1.getDiscountAmount().compareTo(o2.getDiscountAmount()))
                .orElse(null);
    }

    /**
     * Apply discount based on coupon code
     */
    public BigDecimal applyDiscount(String couponCode, User user, Cart cart) {
        List<Offer> offers = getAvailableOffers(user, cart);
        
        for (Offer offer : offers) {
            if (offer.getCode().equals(couponCode)) {
                BigDecimal cartValue = cart.getTotalAmount();
                if (cartValue.compareTo(offer.getMinCartValue()) >= 0) {
                    // Don't let discount exceed cart value
                    if (offer.getDiscountAmount().compareTo(cartValue) > 0) {
                        return cartValue;
                    }
                    return offer.getDiscountAmount();
                }
            }
        }
        
        return BigDecimal.ZERO;
    }

    /**
     * Check if user is new (has no previous orders)
     */
    public boolean isNewUser(User user) {
        return orderRepository.countByUser(user) == 0;
    }
}

