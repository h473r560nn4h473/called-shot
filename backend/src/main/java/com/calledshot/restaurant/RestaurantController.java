package com.calledshot.restaurant;

import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.calledshot.restaurant.dto.RestaurantDetail;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/restaurants")
public class RestaurantController {

	private final RestaurantService restaurantService;

	@GetMapping("/{id}")
	public RestaurantDetail detail(@PathVariable Long id) {
		return restaurantService.getDetail(id);
	}

}
