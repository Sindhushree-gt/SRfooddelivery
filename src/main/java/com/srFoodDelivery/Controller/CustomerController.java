package com.srFoodDelivery.Controller;

import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.validation.Valid;

import com.srFoodDelivery.dto.ReviewForm;
import com.srFoodDelivery.model.Menu;
import com.srFoodDelivery.model.MenuItem;
import com.srFoodDelivery.model.Restaurant;
import com.srFoodDelivery.model.RestaurantTag;
import com.srFoodDelivery.security.CustomUserDetails;
import com.srFoodDelivery.service.CartService;
import com.srFoodDelivery.service.MenuItemService;
import com.srFoodDelivery.service.MenuService;
import com.srFoodDelivery.service.OrderService;
import com.srFoodDelivery.service.RestaurantService;
import com.srFoodDelivery.service.ReviewService;

@Controller
@RequestMapping("/customer")
public class CustomerController {

    private final RestaurantService restaurantService;
    private final MenuService menuService;
    private final MenuItemService menuItemService;
    private final CartService cartService;
    private final ReviewService reviewService;
    private final OrderService orderService;

    public CustomerController(RestaurantService restaurantService, 
                             MenuService menuService,
                             MenuItemService menuItemService,
                             CartService cartService,
                             ReviewService reviewService,
                             OrderService orderService) {
        this.restaurantService = restaurantService;
        this.menuService = menuService;
        this.menuItemService = menuItemService;
        this.cartService = cartService;
        this.reviewService = reviewService;
        this.orderService = orderService;
    }

    @ModelAttribute("cartItemCount")
    public int cartItemCount(@AuthenticationPrincipal CustomUserDetails principal) {
        if (principal == null) {
            return 0;
        }
        return cartService.getItemCount(principal.getUser());
    }

    @GetMapping({"", "/restaurants"})
    public String browseRestaurants(
            @RequestParam(required = false) String search,
            @RequestParam(required = false, name = "tags") List<String> tagParams,
            Model model) {

        Map<String, String> availableTags = RestaurantTag.allTags();
        Set<String> selectedTags = tagParams != null ? new LinkedHashSet<>(tagParams) : new LinkedHashSet<>();
        boolean searchPresent = search != null && !search.trim().isEmpty();

        List<MenuItem> items = Collections.emptyList();
        List<Restaurant> restaurants = Collections.emptyList();
        List<Menu> chefMenus = Collections.emptyList();
        boolean showingItems = !selectedTags.isEmpty() || searchPresent;

        if (searchPresent) {
            // When search is present, only search for food items (case-insensitive)
            String searchLower = search.trim().toLowerCase();
            List<MenuItem> allItems = menuItemService.getAvailableItems();
            items = allItems.stream()
                    .filter(item -> item.getName().toLowerCase().contains(searchLower))
                    .collect(Collectors.toList());
            
            // If tags are also selected, filter by tags as well
            if (!selectedTags.isEmpty()) {
                items = items.stream()
                        .filter(item -> {
                            Set<String> itemTags = item.getTags();
                            if (itemTags == null) {
                                itemTags = Collections.emptySet();
                            }
                            return itemTags.containsAll(selectedTags);
                        })
                        .collect(Collectors.toList());
            }
        } else if (showingItems) {
            // Only tags selected, no search
            items = menuItemService.getAvailableItemsByTags(selectedTags);
        } else {
            // No search, no tags - show restaurants and chef menus
            restaurants = restaurantService.findAll();
            chefMenus = menuService.findByType(Menu.Type.CHEF);
        }

        model.addAttribute("availableTags", availableTags);
        model.addAttribute("selectedTags", selectedTags);
        model.addAttribute("search", search != null ? search : "");
        model.addAttribute("showingItems", showingItems);
        model.addAttribute("items", items);
        model.addAttribute("itemCount", items.size());
        model.addAttribute("restaurants", restaurants);
        model.addAttribute("restaurantCount", restaurants.size());
        model.addAttribute("chefMenus", chefMenus);
        model.addAttribute("chefMenuCount", chefMenus.size());
        model.addAttribute("filtersApplied", showingItems && (!selectedTags.isEmpty() || searchPresent));
        model.addAttribute("searchApplied", searchPresent);
        return "customer/restaurants";
    }

    @GetMapping("/restaurants/{id}")
    public String viewRestaurant(@PathVariable Long id, Model model) {
        Restaurant restaurant = restaurantService.getById(id);
        model.addAttribute("restaurant", restaurant);
        model.addAttribute("menus", menuService.findByRestaurant(restaurant));
        return "customer/restaurant-detail";
    }

    @GetMapping("/menus/{id}")
    public String viewMenu(@PathVariable Long id,
                           @RequestParam(required = false, name = "tags") List<String> tagParams,
                           Model model) {
        Menu menu = menuService.getMenu(id);
        List<MenuItem> allItems = menuItemService.getItemsForMenu(id);
        Map<String, String> availableTags = RestaurantTag.allTags();
        Set<String> selectedTags = tagParams != null ? new HashSet<>(tagParams) : new HashSet<>();

        List<MenuItem> filteredItems = allItems;
        if (!selectedTags.isEmpty()) {
            filteredItems = allItems.stream()
                .filter(item -> {
                    Set<String> itemTags = item.getTags();
                    if (itemTags == null) {
                        itemTags = Collections.emptySet();
                    }
                    return itemTags.containsAll(selectedTags);
                })
                .collect(Collectors.toList());
        }

        model.addAttribute("menu", menu);
        model.addAttribute("items", filteredItems);
        model.addAttribute("availableTags", availableTags);
        model.addAttribute("selectedTags", selectedTags);
        model.addAttribute("originalItemCount", allItems.size());
        model.addAttribute("chefProfile", menu.getChefProfile());
        return "customer/menu-detail";
    }

    @GetMapping("/restaurants/{id}/reviews")
    public String viewRestaurantReviews(@PathVariable Long id, Model model) {
        Restaurant restaurant = restaurantService.getById(id);
        model.addAttribute("restaurant", restaurant);
        model.addAttribute("reviews", reviewService.getRestaurantReviews(restaurant));
        model.addAttribute("averageRating", reviewService.getAverageRating(restaurant));
        return "customer/restaurant-reviews";
    }

    @GetMapping("/restaurants/{id}/review")
    public String showReviewForm(@PathVariable Long id, Model model) {
        Restaurant restaurant = restaurantService.getById(id);
        if (!model.containsAttribute("reviewForm")) {
            model.addAttribute("reviewForm", new ReviewForm());
        }
        model.addAttribute("restaurant", restaurant);
        return "customer/review-form";
    }

    @PostMapping("/restaurants/{id}/review")
    public String submitReview(@PathVariable Long id,
                              @AuthenticationPrincipal CustomUserDetails principal,
                              @Valid @ModelAttribute("reviewForm") ReviewForm form,
                              BindingResult bindingResult,
                              RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            redirectAttributes.addFlashAttribute("org.springframework.validation.BindingResult.reviewForm", bindingResult);
            redirectAttributes.addFlashAttribute("reviewForm", form);
            return "redirect:/customer/restaurants/" + id + "/review";
        }

        try {
            form.setRestaurantId(id);
            reviewService.createReview(principal.getUser(), form);
            redirectAttributes.addFlashAttribute("successMessage", "Review submitted successfully");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/customer/restaurants/" + id + "/review";
        }

        return "redirect:/customer/restaurants/" + id + "/reviews";
    }


    @GetMapping("/orders/{orderId}/track")
    public String trackOrder(@PathVariable Long orderId,
                            @AuthenticationPrincipal CustomUserDetails principal,
                            Model model) {
        com.srFoodDelivery.model.Order order = orderService.getOrder(orderId);
        if (!order.getUser().getId().equals(principal.getUser().getId())) {
            throw new SecurityException("Access denied");
        }
        model.addAttribute("order", order);
        return "customer/track-order";
    }
}
