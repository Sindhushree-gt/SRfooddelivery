package com.srFoodDelivery.Controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.srFoodDelivery.model.Order;
import com.srFoodDelivery.model.OrderStatus;
import com.srFoodDelivery.repository.ChefProfileRepository;
import com.srFoodDelivery.repository.RestaurantRepository;
import com.srFoodDelivery.repository.UserRepository;
import com.srFoodDelivery.service.DonationService;
import com.srFoodDelivery.service.OrderService;

@Controller
@RequestMapping("/admin")
public class AdminController {

    private final UserRepository userRepository;
    private final RestaurantRepository restaurantRepository;
    private final ChefProfileRepository chefProfileRepository;
    private final OrderService orderService;
    private final DonationService donationService;

    public AdminController(UserRepository userRepository,
                          RestaurantRepository restaurantRepository,
                          ChefProfileRepository chefProfileRepository,
                          OrderService orderService,
                          DonationService donationService) {
        this.userRepository = userRepository;
        this.restaurantRepository = restaurantRepository;
        this.chefProfileRepository = chefProfileRepository;
        this.orderService = orderService;
        this.donationService = donationService;
    }

    @GetMapping({"", "/dashboard"})
    public String dashboard(Model model) {
        long totalUsers = userRepository.count();
        long totalRestaurants = restaurantRepository.count();
        long totalOrders = orderService.getAllOrders().size();
        long totalDonations = donationService.getAvailableDonations().size();
        
        model.addAttribute("totalUsers", totalUsers);
        model.addAttribute("totalRestaurants", totalRestaurants);
        model.addAttribute("totalOrders", totalOrders);
        model.addAttribute("totalDonations", totalDonations);
        model.addAttribute("recentOrders", orderService.getAllOrders().stream().limit(10).toList());
        return "admin/dashboard";
    }

    @GetMapping("/users")
    public String listUsers(Model model) {
        model.addAttribute("users", userRepository.findAll());
        return "admin/users";
    }

    @PostMapping("/users/{userId}/delete")
    public String deleteUser(@PathVariable Long userId, RedirectAttributes redirectAttributes) {
        try {
            userRepository.deleteById(userId);
            redirectAttributes.addFlashAttribute("successMessage", "User deleted successfully");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Error deleting user: " + e.getMessage());
        }
        return "redirect:/admin/users";
    }

    @GetMapping("/restaurants")
    public String listRestaurants(Model model) {
        model.addAttribute("restaurants", restaurantRepository.findAll());
        return "admin/restaurants";
    }

    @PostMapping("/restaurants/{restaurantId}/delete")
    public String deleteRestaurant(@PathVariable Long restaurantId, RedirectAttributes redirectAttributes) {
        try {
            restaurantRepository.deleteById(restaurantId);
            redirectAttributes.addFlashAttribute("successMessage", "Restaurant deleted successfully");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Error deleting restaurant: " + e.getMessage());
        }
        return "redirect:/admin/restaurants";
    }

    @GetMapping("/chefs")
    public String listChefs(Model model) {
        model.addAttribute("chefs", chefProfileRepository.findAll());
        return "admin/chefs";
    }

    @PostMapping("/chefs/{chefId}/delete")
    public String deleteChef(@PathVariable Long chefId, RedirectAttributes redirectAttributes) {
        try {
            chefProfileRepository.deleteById(chefId);
            redirectAttributes.addFlashAttribute("successMessage", "Chef profile deleted successfully");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Error deleting chef profile: " + e.getMessage());
        }
        return "redirect:/admin/chefs";
    }

    @GetMapping("/orders")
    public String listOrders(Model model) {
        model.addAttribute("orders", orderService.getAllOrders());
        return "admin/orders";
    }

    @GetMapping("/orders/{orderId}")
    public String viewOrder(@PathVariable Long orderId, Model model) {
        Order order = orderService.getOrder(orderId);
        model.addAttribute("order", order);
        model.addAttribute("statuses", new String[]{
            OrderStatus.NEW,
            OrderStatus.CONFIRMED,
            OrderStatus.PREPARING,
            OrderStatus.OUT_FOR_DELIVERY,
            OrderStatus.DELIVERED,
            OrderStatus.CANCELLED
        });
        return "admin/order-detail";
    }

    @PostMapping("/orders/{orderId}/status")
    public String updateOrderStatus(@PathVariable Long orderId,
                                   @RequestParam("status") String status,
                                   RedirectAttributes redirectAttributes) {
        try {
            orderService.updateStatus(orderId, status);
            redirectAttributes.addFlashAttribute("successMessage", "Order status updated successfully");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Error updating order status: " + e.getMessage());
        }
        return "redirect:/admin/orders/" + orderId;
    }

    @GetMapping("/donations")
    public String listDonations(Model model) {
        model.addAttribute("donations", donationService.getAvailableDonations());
        return "admin/donations";
    }

    @GetMapping("/reviews")
    public String listReviews(Model model) {
        model.addAttribute("restaurants", restaurantRepository.findAll());
        return "admin/reviews";
    }
}

