package com.srFoodDelivery.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.srFoodDelivery.model.Cart;
import com.srFoodDelivery.model.CartItem;
import com.srFoodDelivery.model.ChefProfile;
import com.srFoodDelivery.model.MenuItem;
import com.srFoodDelivery.model.Restaurant;
import com.srFoodDelivery.model.User;
import com.srFoodDelivery.repository.CartRepository;
import com.srFoodDelivery.repository.MenuItemRepository;

@Service
@Transactional
public class CartService {

    private final CartRepository cartRepository;
    private final MenuItemRepository menuItemRepository;

    public CartService(CartRepository cartRepository,
                       MenuItemRepository menuItemRepository) {
        this.cartRepository = cartRepository;
        this.menuItemRepository = menuItemRepository;
    }

    @Transactional(readOnly = true)
    public Optional<Cart> findCart(User user) {
        return cartRepository.findByUser(user);
    }

    public Cart getOrCreateCart(User user) {
        return cartRepository.findByUser(user)
                .orElseGet(() -> {
                    Cart cart = new Cart();
                    cart.setUser(user);
                    cart.setTotalAmount(BigDecimal.ZERO);
                    return cartRepository.save(cart);
                });
    }

    public Cart addItem(User user, Long menuItemId, int quantity) {
        if (quantity < 1) {
            quantity = 1;
        }

        MenuItem menuItem = menuItemRepository.findById(menuItemId)
                .orElseThrow(() -> new IllegalArgumentException("Menu item not found"));
        if (!menuItem.isAvailable()) {
            throw new IllegalArgumentException("This item is currently unavailable.");
        }

        Restaurant itemRestaurant = extractRestaurant(menuItem);
        ChefProfile itemChef = extractChefProfile(menuItem);
        if (itemRestaurant == null && itemChef == null) {
            throw new IllegalArgumentException("Menu item is not associated with a restaurant or chef.");
        }

        Cart cart = getOrCreateCart(user);

        if (itemRestaurant != null) {
            if (cart.getChefProfile() != null) {
                throw new IllegalArgumentException("Please clear your cart before adding items from another restaurant or chef.");
            }
            if (cart.getRestaurant() != null && !Objects.equals(cart.getRestaurant().getId(), itemRestaurant.getId())) {
                throw new IllegalArgumentException("Please clear your cart before adding items from another restaurant or chef.");
            }
            cart.setRestaurant(itemRestaurant);
            cart.setChefProfile(null);
        } else {
            if (cart.getRestaurant() != null) {
                throw new IllegalArgumentException("Please clear your cart before adding items from another restaurant or chef.");
            }
            if (cart.getChefProfile() != null && !Objects.equals(cart.getChefProfile().getId(), itemChef.getId())) {
                throw new IllegalArgumentException("Please clear your cart before adding items from another restaurant or chef.");
            }
            cart.setChefProfile(itemChef);
            cart.setRestaurant(null);
        }

        CartItem existingItem = findItemByMenuItem(cart, menuItemId);
        if (existingItem != null) {
            existingItem.setQuantity(existingItem.getQuantity() + quantity);
            existingItem.setLineTotal(calculateLineTotal(existingItem.getUnitPrice(), existingItem.getQuantity()));
        } else {
            CartItem newItem = new CartItem();
            newItem.setCart(cart);
            newItem.setMenuItem(menuItem);
            newItem.setQuantity(quantity);
            newItem.setUnitPrice(menuItem.getPrice());
            newItem.setLineTotal(calculateLineTotal(menuItem.getPrice(), quantity));
            cart.getItems().add(newItem);
        }

        recalculateTotals(cart);
        return cartRepository.save(cart);
    }

    public Cart updateItemQuantity(User user, Long cartItemId, int quantity) {
        Cart cart = getOrCreateCart(user);
        CartItem item = findItemById(cart, cartItemId);
        if (item == null) {
            throw new IllegalArgumentException("Cart item not found");
        }

        if (quantity < 1) {
            detachItem(item);
            cart.getItems().remove(item);
        } else {
            item.setQuantity(quantity);
            item.setLineTotal(calculateLineTotal(item.getUnitPrice(), quantity));
        }

        recalculateTotals(cart);
        return cartRepository.save(cart);
    }

    public Cart removeItem(User user, Long cartItemId) {
        Cart cart = getOrCreateCart(user);
        CartItem item = findItemById(cart, cartItemId);
        if (item == null) {
            throw new IllegalArgumentException("Cart item not found");
        }

        detachItem(item);
        cart.getItems().remove(item);
        recalculateTotals(cart);
        return cartRepository.save(cart);
    }

    public void clearCart(User user) {
        findCart(user).ifPresent(this::clearCart);
    }

    public void clearCart(Cart cart) {
        for (CartItem item : cart.getItems()) {
            detachItem(item);
        }
        cart.getItems().clear();
        cart.setRestaurant(null);
        cart.setChefProfile(null);
        cart.setTotalAmount(BigDecimal.ZERO);
        cartRepository.save(cart);
    }

    @Transactional(readOnly = true)
    public int getItemCount(User user) {
        return findCart(user)
                .map(c -> c.getItems().stream().mapToInt(CartItem::getQuantity).sum())
                .orElse(0);
    }

    private CartItem findItemById(Cart cart, Long cartItemId) {
        if (cartItemId == null) {
            return null;
        }
        return cart.getItems().stream()
                .filter(item -> cartItemId.equals(item.getId()))
                .findFirst()
                .orElse(null);
    }

    private CartItem findItemByMenuItem(Cart cart, Long menuItemId) {
        return cart.getItems().stream()
                .filter(item -> item.getMenuItem() != null && menuItemId.equals(item.getMenuItem().getId()))
                .findFirst()
                .orElse(null);
    }

    private void recalculateTotals(Cart cart) {
        List<CartItem> items = cart.getItems();
        if (items.isEmpty()) {
            cart.setRestaurant(null);
            cart.setChefProfile(null);
            cart.setTotalAmount(BigDecimal.ZERO);
            return;
        }

        BigDecimal total = BigDecimal.ZERO;
        for (CartItem item : items) {
            BigDecimal lineTotal = calculateLineTotal(item.getUnitPrice(), item.getQuantity());
            item.setLineTotal(lineTotal);
            total = total.add(lineTotal);
        }
        cart.setTotalAmount(total.setScale(2, RoundingMode.HALF_UP));
    }

    private void detachItem(CartItem item) {
        item.setCart(null);
        item.setMenuItem(null);
    }

    private BigDecimal calculateLineTotal(BigDecimal unitPrice, int quantity) {
        if (unitPrice == null) {
            return BigDecimal.ZERO;
        }
        return unitPrice.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);
    }

    private Restaurant extractRestaurant(MenuItem menuItem) {
        if (menuItem.getMenu() == null) {
            return null;
        }
        return menuItem.getMenu().getRestaurant();
    }

    private ChefProfile extractChefProfile(MenuItem menuItem) {
        if (menuItem.getMenu() == null) {
            return null;
        }
        return menuItem.getMenu().getChefProfile();
    }
}
