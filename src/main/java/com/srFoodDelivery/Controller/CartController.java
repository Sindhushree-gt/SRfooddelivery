package com.srFoodDelivery.Controller;

import java.math.BigDecimal;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.srFoodDelivery.model.Cart;
import com.srFoodDelivery.model.PaymentSession;
import com.srFoodDelivery.model.User;
import com.srFoodDelivery.repository.UserRepository;
import com.srFoodDelivery.security.CustomUserDetails;
import com.srFoodDelivery.service.CartService;
import com.srFoodDelivery.service.OfferService;
import com.srFoodDelivery.service.OrderService;


import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

@Controller
@RequestMapping("/customer")
public class CartController {

    private final CartService cartService;
    private final OrderService orderService;
    private final OfferService offerService;
    private final UserRepository userRepository;

    public CartController(CartService cartService, OrderService orderService, OfferService offerService, UserRepository userRepository) {
        this.cartService = cartService;
        this.orderService = orderService;
        this.offerService = offerService;
        this.userRepository = userRepository;
    }

    @ModelAttribute("cartItemCount")
    public int cartItemCount(@AuthenticationPrincipal CustomUserDetails principal) {
        if (principal == null) {
            return 0;
        }
        return cartService.getItemCount(principal.getUser());
    }

    @GetMapping("/cart")
    public String viewCart(@AuthenticationPrincipal CustomUserDetails principal, Model model) {
        User user = requireUser(principal);
        Cart cart = cartService.findCart(user)
                .orElseGet(() -> cartService.getOrCreateCart(user));

        model.addAttribute("cart", cart);
        model.addAttribute("items", cart.getItems());
        model.addAttribute("offers", offerService.getAvailableOffers(user, cart));
        model.addAttribute("user", user);
        return "customer/cart";
    }

    @PostMapping("/cart/add")
    public String addToCart(@AuthenticationPrincipal CustomUserDetails principal,
                            @RequestParam("menuItemId") Long menuItemId,
                            @RequestParam(name = "quantity", defaultValue = "1") int quantity,
                            @RequestParam(name = "returnUrl", required = false) String returnUrl,
                            @RequestParam(name = "returnQuery", required = false) String returnQuery,
                            HttpServletRequest request,
                            RedirectAttributes redirectAttributes) {
        User user = requireUser(principal);
        try {
            cartService.addItem(user, menuItemId, quantity);
            redirectAttributes.addFlashAttribute("successMessage", "Item added to cart.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:" + buildRedirect(returnUrl, returnQuery, request);
    }

    @PostMapping("/cart/update")
    public String updateCartItem(@AuthenticationPrincipal CustomUserDetails principal,
                                 @RequestParam("cartItemId") Long cartItemId,
                                 @RequestParam("quantity") int quantity,
                                 RedirectAttributes redirectAttributes) {
        User user = requireUser(principal);
        try {
            cartService.updateItemQuantity(user, cartItemId, quantity);
            redirectAttributes.addFlashAttribute("successMessage", "Cart updated.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/customer/cart";
    }

    @PostMapping("/cart/remove")
    public String removeCartItem(@AuthenticationPrincipal CustomUserDetails principal,
                                 @RequestParam("cartItemId") Long cartItemId,
                                 RedirectAttributes redirectAttributes) {
        User user = requireUser(principal);
        try {
            cartService.removeItem(user, cartItemId);
            redirectAttributes.addFlashAttribute("successMessage", "Item removed from cart.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/customer/cart";
    }

    @PostMapping("/cart/clear")
    public String clearCart(@AuthenticationPrincipal CustomUserDetails principal,
                             RedirectAttributes redirectAttributes) {
        User user = requireUser(principal);
        cartService.clearCart(user);
        redirectAttributes.addFlashAttribute("successMessage", "Cart cleared.");
        return "redirect:/customer/cart";
    }

    @PostMapping("/cart/checkout")
    public String checkout(@AuthenticationPrincipal CustomUserDetails principal,
                           @RequestParam("deliveryAddress") String deliveryAddress,
                           @RequestParam(name = "deliveryLocation", required = false) String deliveryLocation,
                           @RequestParam(name = "specialInstructions", required = false) String specialInstructions,
                           @RequestParam(name = "couponCode", required = false) String couponCode,
                           HttpSession session,
                           RedirectAttributes redirectAttributes) {
        User user = requireUser(principal);
        if (!StringUtils.hasText(deliveryAddress)) {
            redirectAttributes.addFlashAttribute("errorMessage", "Please provide a delivery address.");
            return "redirect:/customer/cart";
        }

        Cart cart = cartService.findCart(user).orElse(null);
        if (cart == null || cart.getItems().isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Your cart is empty.");
            return "redirect:/customer/cart";
        }

        // Save delivery location to user
        if (StringUtils.hasText(deliveryLocation)) {
            user.setDeliveryLocation(deliveryLocation.trim());
            userRepository.save(user);
        }

        // Calculate discount
        BigDecimal discount = BigDecimal.ZERO;
        String appliedCoupon = null;
        if (StringUtils.hasText(couponCode)) {
            discount = offerService.applyDiscount(couponCode, user, cart);
            if (discount.compareTo(BigDecimal.ZERO) > 0) {
                appliedCoupon = couponCode;
            }
        }

        PaymentSession paymentSession = new PaymentSession(deliveryAddress.trim(),
                StringUtils.hasText(specialInstructions) ? specialInstructions.trim() : null,
                deliveryLocation != null ? deliveryLocation.trim() : null,
                discount,
                appliedCoupon);
        session.setAttribute(PaymentController.PAYMENT_SESSION_ATTRIBUTE, paymentSession);

        return "redirect:/customer/payment";
    }

    @GetMapping("/orders")
    public String orderHistory(@AuthenticationPrincipal CustomUserDetails principal, Model model) {
        User user = requireUser(principal);
        model.addAttribute("orders", orderService.getOrderHistory(user));
        return "customer/orders";
    }

    private User requireUser(CustomUserDetails principal) {
        if (principal == null) {
            throw new IllegalStateException("User is not authenticated");
        }
        return principal.getUser();
    }

    private String buildRedirect(String returnUrl, String returnQuery, HttpServletRequest request) {
        String path = null;
        String query = StringUtils.hasText(returnQuery) ? returnQuery : null;

        if (StringUtils.hasText(returnUrl)) {
            String trimmed = returnUrl.trim();
            int queryIndex = trimmed.indexOf('?');
            if (queryIndex >= 0) {
                path = trimmed.substring(0, queryIndex);
                if (!StringUtils.hasText(query) && queryIndex < trimmed.length() - 1) {
                    query = trimmed.substring(queryIndex + 1);
                }
            } else {
                path = trimmed;
            }
        }

        if (request != null) {
            String referer = request.getHeader("Referer");
            if (StringUtils.hasText(referer)) {
                try {
                    java.net.URI refererUri = java.net.URI.create(referer);
                    if (!StringUtils.hasText(path)) {
                        path = refererUri.getPath();
                    }
                    if (!StringUtils.hasText(query)) {
                        query = refererUri.getQuery();
                    }
                } catch (IllegalArgumentException ignored) {
                    // Ignore malformed referer headers and fall back to default path.
                }
            }
        }

        path = resolvePath(path);

        if (StringUtils.hasText(query)) {
            return path + (query.startsWith("?") ? query : "?" + query);
        }
        return path;
    }

    private String resolvePath(String candidate) {
        if (StringUtils.hasText(candidate) && candidate.startsWith("/")) {
            return candidate;
        }
        return "/customer/restaurants";
    }
}
