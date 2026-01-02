package com.srFoodDelivery.Controller;

import java.time.YearMonth;
import java.util.Locale;
import java.util.regex.Pattern;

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

import com.srFoodDelivery.model.PaymentSession;
import com.srFoodDelivery.model.User;
import com.srFoodDelivery.security.CustomUserDetails;
import com.srFoodDelivery.service.CartService;
import com.srFoodDelivery.service.OrderService;

import jakarta.servlet.http.HttpSession;

@Controller
@RequestMapping("/customer")
public class PaymentController {

    public static final String PAYMENT_SESSION_ATTRIBUTE = "PAYMENT_SESSION";

    private static final String OPTION_UPI = "UPI";
    private static final String OPTION_CARD = "CARD";
    private static final String OPTION_COD = "COD";

    private static final Pattern UPI_PATTERN = Pattern.compile("^[\\w.\\-]{2,}@[A-Za-z]{2,}$");
    private static final Pattern CARD_NUMBER_PATTERN = Pattern.compile("^\\d{16}$");
    private static final Pattern CARD_EXPIRY_PATTERN = Pattern.compile("^(0[1-9]|1[0-2])\\/\\d{2}$");
    private static final Pattern CARD_CVV_PATTERN = Pattern.compile("^\\d{3,4}$");

    private final CartService cartService;
    private final OrderService orderService;

    public PaymentController(CartService cartService, OrderService orderService) {
        this.cartService = cartService;
        this.orderService = orderService;
    }

    @ModelAttribute("cartItemCount")
    public int cartItemCount(@AuthenticationPrincipal CustomUserDetails principal) {
        if (principal == null) {
            return 0;
        }
        return cartService.getItemCount(principal.getUser());
    }

    @GetMapping("/payment")
    public String paymentPage(@AuthenticationPrincipal CustomUserDetails principal,
                              HttpSession session,
                              Model model,
                              RedirectAttributes redirectAttributes) {
        User user = requireUser(principal);

        var cart = cartService.findCart(user).orElse(null);
        if (cart == null || cart.getItems().isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Your cart is empty.");
            return "redirect:/customer/cart";
        }

        PaymentSession paymentSession = (PaymentSession) session.getAttribute(PAYMENT_SESSION_ATTRIBUTE);
        if (paymentSession == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "Checkout session expired. Please try again.");
            return "redirect:/customer/cart";
        }

        if (!StringUtils.hasText(paymentSession.getSelectedPaymentOption())) {
            paymentSession.setSelectedPaymentOption(OPTION_UPI);
        }

        model.addAttribute("cart", cart);
        model.addAttribute("items", cart.getItems());
        model.addAttribute("paymentSession", paymentSession);
        return "customer/payment";
    }

    @PostMapping("/payment/confirm")
    public String confirmPayment(@AuthenticationPrincipal CustomUserDetails principal,
                                 HttpSession session,
                                 RedirectAttributes redirectAttributes,
                                 @RequestParam(name = "paymentOption", required = false) String paymentOption,
                                 @RequestParam(name = "upiId", required = false) String upiId,
                                 @RequestParam(name = "cardHolderName", required = false) String cardHolderName,
                                 @RequestParam(name = "cardNumber", required = false) String cardNumber,
                                 @RequestParam(name = "cardExpiry", required = false) String cardExpiry,
                                 @RequestParam(name = "cardCvv", required = false) String cardCvv) {
        User user = requireUser(principal);

        PaymentSession paymentSession = (PaymentSession) session.getAttribute(PAYMENT_SESSION_ATTRIBUTE);
        if (paymentSession == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "Checkout session expired. Please try again.");
            return "redirect:/customer/cart";
        }

        String normalizedOption = paymentOption != null ? paymentOption.trim().toUpperCase(Locale.ENGLISH) : "";
        if (!StringUtils.hasText(normalizedOption)) {
            redirectAttributes.addFlashAttribute("errorMessage", "Please select a payment option.");
            return "redirect:/customer/payment";
        }
        paymentSession.setSelectedPaymentOption(normalizedOption);

        if (OPTION_COD.equals(normalizedOption)) {
            return finalizeOrder(session, redirectAttributes, paymentSession, user, "Cash on Delivery");
        }

        if (OPTION_UPI.equals(normalizedOption)) {
            String trimmedUpi = upiId != null ? upiId.trim() : "";
            paymentSession.setUpiId(trimmedUpi);
            if (!StringUtils.hasText(trimmedUpi) || !UPI_PATTERN.matcher(trimmedUpi).matches()) {
                redirectAttributes.addFlashAttribute("errorMessage", "Enter a valid UPI ID (example: name@bank).");
                return "redirect:/customer/payment";
            }
            return finalizeOrder(session, redirectAttributes, paymentSession, user, "UPI");
        }

        if (OPTION_CARD.equals(normalizedOption)) {
            String holder = cardHolderName != null ? cardHolderName.trim() : "";
            String numberInput = cardNumber != null ? cardNumber.replaceAll("[\\s-]", "") : "";
            String expiryInput = cardExpiry != null ? cardExpiry.trim() : "";
            String cvvInput = cardCvv != null ? cardCvv.trim() : "";

            paymentSession.setCardHolderName(holder);
            paymentSession.setCardNumber(numberInput);
            paymentSession.setCardExpiry(expiryInput);

            String validationMessage = validateCard(holder, numberInput, expiryInput, cvvInput);
            if (validationMessage != null) {
                redirectAttributes.addFlashAttribute("errorMessage", validationMessage);
                return "redirect:/customer/payment";
            }

            paymentSession.setCardCvv(null);
            return finalizeOrder(session, redirectAttributes, paymentSession, user, "Card");
        }

        redirectAttributes.addFlashAttribute("errorMessage", "Unsupported payment option selected.");
        return "redirect:/customer/payment";
    }

    @PostMapping("/payment/cancel")
    public String cancelPayment(HttpSession session, RedirectAttributes redirectAttributes) {
        session.removeAttribute(PAYMENT_SESSION_ATTRIBUTE);
        redirectAttributes.addFlashAttribute("infoMessage", "Payment cancelled.");
        return "redirect:/customer/cart";
    }

    private String finalizeOrder(HttpSession session,
                                 RedirectAttributes redirectAttributes,
                                 PaymentSession paymentSession,
                                 User user,
                                 String paymentDisplayName) {
        try {
            orderService.placeOrder(user, paymentSession.getDeliveryAddress(), paymentSession.getSpecialInstructions(),
                    paymentSession.getDeliveryLocation(), paymentSession.getDiscountAmount(), paymentSession.getAppliedCoupon());
            redirectAttributes.addFlashAttribute("successMessage",
                    "Order placed successfully using " + paymentDisplayName + "!");
            session.removeAttribute(PAYMENT_SESSION_ATTRIBUTE);
            return "redirect:/customer/orders";
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/customer/payment";
        }
    }

    private String validateCard(String holder, String number, String expiry, String cvv) {
        if (!StringUtils.hasText(holder)) {
            return "Card holder name is required.";
        }
        if (!CARD_NUMBER_PATTERN.matcher(number).matches()) {
            return "Enter a 16-digit card number without spaces.";
        }
        if (!CARD_EXPIRY_PATTERN.matcher(expiry).matches()) {
            return "Enter expiry in MM/YY format.";
        }
        if (isExpired(expiry)) {
            return "Card expiry must be in the future.";
        }
        if (!CARD_CVV_PATTERN.matcher(cvv).matches()) {
            return "Enter a valid 3 or 4 digit CVV.";
        }
        return null;
    }

    private boolean isExpired(String expiry) {
        if (!CARD_EXPIRY_PATTERN.matcher(expiry).matches()) {
            return true;
        }
        int month = Integer.parseInt(expiry.substring(0, 2));
        int year = Integer.parseInt(expiry.substring(3, 5));
        YearMonth cardYearMonth = YearMonth.of(2000 + year, month);
        return cardYearMonth.isBefore(YearMonth.now());
    }

    private User requireUser(CustomUserDetails principal) {
        if (principal == null) {
            throw new IllegalStateException("User is not authenticated");
        }
        return principal.getUser();
    }
}
