package com.srFoodDelivery.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.srFoodDelivery.dto.RestaurantForm;
import com.srFoodDelivery.model.Restaurant;
import com.srFoodDelivery.model.User;
import com.srFoodDelivery.repository.RestaurantRepository;

@Service
@Transactional(readOnly = true)
public class RestaurantService {

    private final RestaurantRepository restaurantRepository;
    private final ImageService imageService;

    public RestaurantService(RestaurantRepository restaurantRepository, ImageService imageService) {
        this.restaurantRepository = restaurantRepository;
        this.imageService = imageService;
    }

    @Transactional
    public Restaurant createRestaurant(RestaurantForm form, User owner) {
        Restaurant restaurant = new Restaurant();
        restaurant.setName(form.getName());
        restaurant.setDescription(form.getDescription());
        restaurant.setAddress(form.getAddress());
        restaurant.setContactNumber(form.getContactNumber());
        
        // Auto-generate image URL if not provided
        if (form.getImageUrl() == null || form.getImageUrl().trim().isEmpty()) {
            restaurant.setImageUrl(imageService.getImageUrlForRestaurant(form.getName()));
        } else {
            restaurant.setImageUrl(form.getImageUrl());
        }
        
        restaurant.setOpeningTime(form.getOpeningTime());
        restaurant.setClosingTime(form.getClosingTime());
        restaurant.setOwner(owner);
        return restaurantRepository.save(restaurant);
    }

    public Restaurant getOwnedRestaurant(Long id, User owner) {
        Restaurant restaurant = restaurantRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Restaurant not found"));
        if (!restaurant.getOwner().getId().equals(owner.getId())) {
            throw new SecurityException("Access denied");
        }
        ensureImageUrl(restaurant);
        return restaurant;
    }
    
    /**
     * Get restaurant for editing without calling ensureImageUrl
     * This preserves the user's custom imageUrl
     */
    public Restaurant getRestaurantForEdit(Long id, User owner) {
        Restaurant restaurant = restaurantRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Restaurant not found"));
        if (!restaurant.getOwner().getId().equals(owner.getId())) {
            throw new SecurityException("Access denied");
        }
        // Don't call ensureImageUrl here - preserve whatever is in the database
        return restaurant;
    }

    @Transactional
    public Restaurant updateRestaurant(Long id, RestaurantForm form, User owner) {
        // Get restaurant without calling ensureImageUrl to avoid overwriting user's input
        Restaurant restaurant = restaurantRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Restaurant not found"));
        if (!restaurant.getOwner().getId().equals(owner.getId())) {
            throw new SecurityException("Access denied");
        }
        
        restaurant.setName(form.getName());
        restaurant.setDescription(form.getDescription());
        restaurant.setAddress(form.getAddress());
        restaurant.setContactNumber(form.getContactNumber());
        
        // Handle imageUrl: Always use form's value if provided, otherwise keep existing
        String formImageUrl = form.getImageUrl();
        if (formImageUrl != null && !formImageUrl.trim().isEmpty()) {
            // User provided a URL in the form - use it (trimmed)
            String trimmedUrl = formImageUrl.trim();
            restaurant.setImageUrl(trimmedUrl);
            System.out.println("DEBUG: Setting imageUrl from form: " + trimmedUrl);
        } else {
            // Form field is empty - keep existing URL if it exists, otherwise auto-generate
            if (restaurant.getImageUrl() == null || restaurant.getImageUrl().trim().isEmpty()) {
                restaurant.setImageUrl(imageService.getImageUrlForRestaurant(form.getName()));
                System.out.println("DEBUG: Auto-generating imageUrl");
            } else {
                System.out.println("DEBUG: Keeping existing imageUrl: " + restaurant.getImageUrl());
            }
        }
        
        restaurant.setOpeningTime(form.getOpeningTime());
        restaurant.setClosingTime(form.getClosingTime());
        
        Restaurant saved = restaurantRepository.save(restaurant);
        restaurantRepository.flush();
        
        System.out.println("DEBUG: Saved restaurant ID " + saved.getId() + " with imageUrl: " + saved.getImageUrl());
        return saved;
    }

    @Transactional
    public void deleteRestaurant(Long id, User owner) {
        Restaurant restaurant = getOwnedRestaurant(id, owner);
        restaurantRepository.delete(restaurant);
    }

    public List<Restaurant> findByOwner(User owner) {
        List<Restaurant> restaurants = restaurantRepository.findByOwner(owner);
        ensureImageUrls(restaurants);
        return restaurants;
    }

    public List<Restaurant> findAll() {
        List<Restaurant> restaurants = restaurantRepository.findAll();
        ensureImageUrls(restaurants);
        return restaurants;
    }

    public Restaurant getById(Long id) {
        Restaurant restaurant = restaurantRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Restaurant not found"));
        ensureImageUrl(restaurant);
        return restaurant;
    }
    
    private void ensureImageUrls(List<Restaurant> restaurants) {
        for (Restaurant restaurant : restaurants) {
            ensureImageUrl(restaurant);
        }
    }
    
    private void ensureImageUrl(Restaurant restaurant) {
        // Only auto-generate if imageUrl is truly null or empty (after trimming)
        // Don't overwrite user-provided URLs
        String currentUrl = restaurant.getImageUrl();
        if (currentUrl == null || currentUrl.trim().isEmpty()) {
            restaurant.setImageUrl(imageService.getImageUrlForRestaurant(restaurant.getName()));
        }
    }
}
