package com.srFoodDelivery.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.srFoodDelivery.model.Menu;
import com.srFoodDelivery.model.MenuItem;

public interface MenuItemRepository extends JpaRepository<MenuItem, Long> {
    List<MenuItem> findByMenu(Menu menu);

    List<MenuItem> findByAvailableTrue();

    List<MenuItem> findByAvailableTrueAndTagsIn(Collection<String> tags);
}
