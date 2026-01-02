package com.srFoodDelivery.Controller;

import java.util.List;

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

import com.srFoodDelivery.model.RestaurantTag;

import com.srFoodDelivery.dto.DonationForm;
import com.srFoodDelivery.dto.MenuForm;
import com.srFoodDelivery.dto.MenuItemForm;
import com.srFoodDelivery.dto.RestaurantForm;
import com.srFoodDelivery.model.Menu;
import com.srFoodDelivery.model.MenuItem;
import com.srFoodDelivery.model.Restaurant;
import com.srFoodDelivery.model.User;
import com.srFoodDelivery.security.CustomUserDetails;
import com.srFoodDelivery.model.Order;
import com.srFoodDelivery.service.DonationService;
import com.srFoodDelivery.service.MenuItemService;
import com.srFoodDelivery.service.MenuService;
import com.srFoodDelivery.service.OrderService;
import com.srFoodDelivery.service.RestaurantService;

import jakarta.validation.Valid;

@Controller
@RequestMapping("/owner")
public class OwnerController {

    private final RestaurantService restaurantService;
    private final MenuService menuService;
    private final MenuItemService menuItemService;
    private final DonationService donationService;
    private final OrderService orderService;

    public OwnerController(RestaurantService restaurantService,
                           MenuService menuService,
                           MenuItemService menuItemService,
                           DonationService donationService,
                           OrderService orderService) {
        this.restaurantService = restaurantService;
        this.menuService = menuService;
        this.menuItemService = menuItemService;
        this.donationService = donationService;
        this.orderService = orderService;
    }

    @GetMapping({"", "/dashboard"})
    public String dashboard(@AuthenticationPrincipal CustomUserDetails principal, Model model) {
        User owner = principal.getUser();
        List<Restaurant> restaurants = restaurantService.findByOwner(owner);
        int menuCount = restaurants.stream()
                .map(Restaurant::getMenus)
                .filter(menus -> menus != null)
                .mapToInt(List::size)
                .sum();

        model.addAttribute("owner", owner);
        model.addAttribute("restaurants", restaurants);
        model.addAttribute("menuCount", menuCount);
        return "owner/dashboard";
    }

    @GetMapping("/restaurants/new")
    public String newRestaurant(Model model) {
        if (!model.containsAttribute("restaurantForm")) {
            model.addAttribute("restaurantForm", new RestaurantForm());
        }
        return "owner/restaurant-form";
    }

    @PostMapping("/restaurants")
    public String createRestaurant(@AuthenticationPrincipal CustomUserDetails principal,
                                   @Valid @ModelAttribute("restaurantForm") RestaurantForm form,
                                   BindingResult bindingResult,
                                   Model model) {
        if (bindingResult.hasErrors()) {
            return "owner/restaurant-form";
        }

        restaurantService.createRestaurant(form, principal.getUser());
        return "redirect:/owner/dashboard";
    }

    @GetMapping("/restaurants/{id}/edit")
    public String editRestaurant(@PathVariable Long id,
                                 @AuthenticationPrincipal CustomUserDetails principal,
                                 Model model) {
        // Get restaurant directly without calling ensureImageUrl to preserve user's imageUrl
        Restaurant restaurant = restaurantService.getRestaurantForEdit(id, principal.getUser());
        model.addAttribute("restaurantId", restaurant.getId());
        model.addAttribute("restaurantForm", toRestaurantForm(restaurant));
        return "owner/restaurant-form";
    }

    @PostMapping("/restaurants/{id}/edit")
    public String updateRestaurant(@PathVariable Long id,
                                   @AuthenticationPrincipal CustomUserDetails principal,
                                   @Valid @ModelAttribute("restaurantForm") RestaurantForm form,
                                   BindingResult bindingResult,
                                   Model model) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("restaurantId", id);
            return "owner/restaurant-form";
        }

        restaurantService.updateRestaurant(id, form, principal.getUser());
        return "redirect:/owner/dashboard";
    }

    @PostMapping("/restaurants/{id}/delete")
    public String deleteRestaurant(@PathVariable Long id,
                                   @AuthenticationPrincipal CustomUserDetails principal) {
        restaurantService.deleteRestaurant(id, principal.getUser());
        return "redirect:/owner/dashboard";
    }

    @GetMapping("/restaurants/{restaurantId}/menus")
    public String listMenus(@PathVariable Long restaurantId,
                             @AuthenticationPrincipal CustomUserDetails principal,
                             Model model) {
        Restaurant restaurant = restaurantService.getOwnedRestaurant(restaurantId, principal.getUser());
        List<Menu> menus = menuService.findByRestaurant(restaurant);
        model.addAttribute("restaurant", restaurant);
        model.addAttribute("menus", menus);
        return "owner/menus";
    }

    @GetMapping("/restaurants/{restaurantId}/menus/new")
    public String newMenu(@PathVariable Long restaurantId,
                          @AuthenticationPrincipal CustomUserDetails principal,
                          Model model) {
        Restaurant restaurant = restaurantService.getOwnedRestaurant(restaurantId, principal.getUser());
        MenuForm form = new MenuForm();
        form.setType(Menu.Type.RESTAURANT.name());
        form.setRestaurantId(restaurant.getId());
        model.addAttribute("restaurant", restaurant);
        model.addAttribute("menuForm", form);
        return "owner/menu-form";
    }

    @PostMapping("/restaurants/{restaurantId}/menus")
    public String createMenu(@PathVariable Long restaurantId,
                             @AuthenticationPrincipal CustomUserDetails principal,
                             @Valid @ModelAttribute("menuForm") MenuForm form,
                             BindingResult bindingResult,
                             Model model) {
        Restaurant restaurant = restaurantService.getOwnedRestaurant(restaurantId, principal.getUser());
        form.setType(Menu.Type.RESTAURANT.name());
        form.setRestaurantId(restaurant.getId());

        if (bindingResult.hasErrors()) {
            model.addAttribute("restaurant", restaurant);
            return "owner/menu-form";
        }

        menuService.createMenu(form);
        return "redirect:/owner/restaurants/" + restaurantId + "/menus";
    }

    @GetMapping("/menus/{menuId}/edit")
    public String editMenu(@PathVariable Long menuId,
                           @AuthenticationPrincipal CustomUserDetails principal,
                           Model model) {
        Menu menu = requireOwnedMenu(menuId, principal.getUser());
        MenuForm form = toMenuForm(menu);
        model.addAttribute("menuId", menu.getId());
        model.addAttribute("restaurant", menu.getRestaurant());
        model.addAttribute("menuForm", form);
        return "owner/menu-form";
    }

    @PostMapping("/menus/{menuId}/edit")
    public String updateMenu(@PathVariable Long menuId,
                             @AuthenticationPrincipal CustomUserDetails principal,
                             @Valid @ModelAttribute("menuForm") MenuForm form,
                             BindingResult bindingResult,
                             Model model) {
        Menu menu = requireOwnedMenu(menuId, principal.getUser());
        form.setType(Menu.Type.RESTAURANT.name());
        form.setRestaurantId(menu.getRestaurant().getId());

        if (bindingResult.hasErrors()) {
            model.addAttribute("menuId", menuId);
            model.addAttribute("restaurant", menu.getRestaurant());
            return "owner/menu-form";
        }

        menuService.updateMenu(menuId, form);
        return "redirect:/owner/restaurants/" + menu.getRestaurant().getId() + "/menus";
    }

    @PostMapping("/menus/{menuId}/delete")
    public String deleteMenu(@PathVariable Long menuId,
                             @AuthenticationPrincipal CustomUserDetails principal) {
        Menu menu = requireOwnedMenu(menuId, principal.getUser());
        Long restaurantId = menu.getRestaurant().getId();
        menuService.deleteMenu(menuId);
        return "redirect:/owner/restaurants/" + restaurantId + "/menus";
    }

    @GetMapping("/menus/{menuId}/items")
    public String listMenuItems(@PathVariable Long menuId,
                                @AuthenticationPrincipal CustomUserDetails principal,
                                Model model) {
        Menu menu = requireOwnedMenu(menuId, principal.getUser());
        List<MenuItem> items = menuItemService.getItemsForMenu(menuId);
        model.addAttribute("menu", menu);
        model.addAttribute("items", items);
        return "owner/menu-items";
    }

    @GetMapping("/menus/{menuId}/items/new")
    public String newMenuItem(@PathVariable Long menuId,
                              @AuthenticationPrincipal CustomUserDetails principal,
                              Model model) {
        Menu menu = requireOwnedMenu(menuId, principal.getUser());
        if (!model.containsAttribute("menuItemForm")) {
            model.addAttribute("menuItemForm", new MenuItemForm());
        }
        model.addAttribute("menu", menu);
        addMenuItemTagOptions(model);
        return "owner/menu-item-form";
    }

    @PostMapping("/menus/{menuId}/items")
    public String createMenuItem(@PathVariable Long menuId,
                                 @AuthenticationPrincipal CustomUserDetails principal,
                                 @Valid @ModelAttribute("menuItemForm") MenuItemForm form,
                                 BindingResult bindingResult,
                                 Model model) {
        Menu menu = requireOwnedMenu(menuId, principal.getUser());
        if (bindingResult.hasErrors()) {
            model.addAttribute("menu", menu);
            addMenuItemTagOptions(model);
            return "owner/menu-item-form";
        }

        menuItemService.addMenuItem(menuId, form);
        return "redirect:/owner/menus/" + menuId + "/items";
    }

    @GetMapping("/items/{itemId}/edit")
    public String editMenuItem(@PathVariable Long itemId,
                               @AuthenticationPrincipal CustomUserDetails principal,
                               Model model) {
        MenuItem item = requireOwnedMenuItem(itemId, principal.getUser());
        MenuItemForm form = toMenuItemForm(item);
        model.addAttribute("itemId", item.getId());
        model.addAttribute("menu", item.getMenu());
        model.addAttribute("menuItemForm", form);
        addMenuItemTagOptions(model);
        return "owner/menu-item-form";
    }

    @PostMapping("/items/{itemId}/edit")
    public String updateMenuItem(@PathVariable Long itemId,
                                 @AuthenticationPrincipal CustomUserDetails principal,
                                 @Valid @ModelAttribute("menuItemForm") MenuItemForm form,
                                 BindingResult bindingResult,
                                 Model model) {
        MenuItem item = requireOwnedMenuItem(itemId, principal.getUser());
        if (bindingResult.hasErrors()) {
            model.addAttribute("itemId", itemId);
            model.addAttribute("menu", item.getMenu());
            addMenuItemTagOptions(model);
            return "owner/menu-item-form";
        }

        menuItemService.updateMenuItem(itemId, form);
        return "redirect:/owner/menus/" + item.getMenu().getId() + "/items";
    }

    @PostMapping("/items/{itemId}/delete")
    public String deleteMenuItem(@PathVariable Long itemId,
                                 @AuthenticationPrincipal CustomUserDetails principal) {
        MenuItem item = requireOwnedMenuItem(itemId, principal.getUser());
        Long menuId = item.getMenu().getId();
        menuItemService.deleteMenuItem(itemId);
        return "redirect:/owner/menus/" + menuId + "/items";
    }

    @GetMapping("/restaurants/{restaurantId}/donations")
    public String listDonations(@PathVariable Long restaurantId,
                                @AuthenticationPrincipal CustomUserDetails principal,
                                Model model) {
        Restaurant restaurant = restaurantService.getOwnedRestaurant(restaurantId, principal.getUser());
        model.addAttribute("restaurant", restaurant);
        model.addAttribute("donations", donationService.getRestaurantDonations(restaurant));
        return "owner/donations";
    }

    @GetMapping("/restaurants/{restaurantId}/donations/new")
    public String newDonation(@PathVariable Long restaurantId,
                              @AuthenticationPrincipal CustomUserDetails principal,
                              Model model) {
        Restaurant restaurant = restaurantService.getOwnedRestaurant(restaurantId, principal.getUser());
        if (!model.containsAttribute("donationForm")) {
            model.addAttribute("donationForm", new DonationForm());
        }
        model.addAttribute("restaurant", restaurant);
        return "owner/donation-form";
    }

    @PostMapping("/restaurants/{restaurantId}/donations")
    public String createDonation(@PathVariable Long restaurantId,
                                 @AuthenticationPrincipal CustomUserDetails principal,
                                 @Valid @ModelAttribute("donationForm") DonationForm form,
                                 BindingResult bindingResult,
                                 Model model) {
        Restaurant restaurant = restaurantService.getOwnedRestaurant(restaurantId, principal.getUser());
        if (bindingResult.hasErrors()) {
            model.addAttribute("restaurant", restaurant);
            return "owner/donation-form";
        }

        try {
            donationService.createDonation(restaurant, form);
        } catch (IllegalStateException ex) {
            bindingResult.reject("donation.error", ex.getMessage());
            model.addAttribute("restaurant", restaurant);
            return "owner/donation-form";
        }

        return "redirect:/owner/restaurants/" + restaurantId + "/donations";
    }

    @GetMapping("/restaurants/{restaurantId}/orders")
    public String listOrders(@PathVariable Long restaurantId,
                             @AuthenticationPrincipal CustomUserDetails principal,
                             Model model) {
        Restaurant restaurant = restaurantService.getOwnedRestaurant(restaurantId, principal.getUser());
        model.addAttribute("restaurant", restaurant);
        model.addAttribute("orders", orderService.getRestaurantOrders(restaurant));
        return "owner/orders";
    }

    @PostMapping("/orders/{orderId}/status")
    public String updateOrderStatus(@PathVariable Long orderId,
                                    @AuthenticationPrincipal CustomUserDetails principal,
                                    @RequestParam("status") String status) {
        Order order = orderService.getOrder(orderId);
        Restaurant restaurant = restaurantService.getOwnedRestaurant(order.getRestaurant().getId(), principal.getUser());
        orderService.updateStatus(orderId, status);
        return "redirect:/owner/restaurants/" + restaurant.getId() + "/orders";
    }

    private RestaurantForm toRestaurantForm(Restaurant restaurant) {
        RestaurantForm form = new RestaurantForm();
        form.setName(restaurant.getName());
        form.setDescription(restaurant.getDescription());
        form.setAddress(restaurant.getAddress());
        form.setContactNumber(restaurant.getContactNumber());
        form.setImageUrl(restaurant.getImageUrl());
        form.setOpeningTime(restaurant.getOpeningTime());
        form.setClosingTime(restaurant.getClosingTime());
        return form;
    }

    private MenuForm toMenuForm(Menu menu) {
        MenuForm form = new MenuForm();
        form.setTitle(menu.getTitle());
        form.setDescription(menu.getDescription());
        form.setType(Menu.Type.RESTAURANT.name());
        if (menu.getRestaurant() != null) {
            form.setRestaurantId(menu.getRestaurant().getId());
        }
        return form;
    }

    private MenuItemForm toMenuItemForm(MenuItem item) {
        MenuItemForm form = new MenuItemForm();
        form.setName(item.getName());
        form.setDescription(item.getDescription());
        form.setPrice(item.getPrice());
        form.setAvailable(item.isAvailable());
        form.setTags(item.getTags());
        form.setImageUrl(item.getImageUrl());
        return form;
    }

    private void addMenuItemTagOptions(Model model) {
        model.addAttribute("availableTags", RestaurantTag.allTags());
    }

    private Menu requireOwnedMenu(Long menuId, User owner) {
        Menu menu = menuService.getMenu(menuId);
        if (menu.getRestaurant() == null || !menu.getRestaurant().getOwner().getId().equals(owner.getId())) {
            throw new SecurityException("Access denied");
        }
        return menu;
    }

    private MenuItem requireOwnedMenuItem(Long itemId, User owner) {
        // Use getMenuItemForEdit when loading for edit form to preserve imageUrl
        MenuItem item = menuItemService.getMenuItemForEdit(itemId);
        if (item.getMenu().getRestaurant() == null || !item.getMenu().getRestaurant().getOwner().getId().equals(owner.getId())) {
            throw new SecurityException("Access denied");
        }
        return item;
    }
}
