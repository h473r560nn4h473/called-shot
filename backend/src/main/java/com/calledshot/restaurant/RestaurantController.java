package com.calledshot.restaurant;

import java.util.List;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.calledshot.restaurant.dto.RestaurantDetail;
import com.calledshot.restaurant.dto.RestaurantSearchRequest;
import com.calledshot.restaurant.dto.RestaurantSummary;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/restaurants")
public class RestaurantController {

	private final RestaurantService restaurantService;

	@GetMapping("/search")
	public List<RestaurantSummary> search(@Valid @ModelAttribute RestaurantSearchRequest request) {
		return restaurantService.search(request);
	}

	@GetMapping("/{id}")
	public RestaurantDetail detail(@PathVariable Long id) {
		return restaurantService.getDetail(id);
	}

}
