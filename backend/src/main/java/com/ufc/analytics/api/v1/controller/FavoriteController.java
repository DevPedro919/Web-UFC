package com.ufc.analytics.api.v1.controller;

import com.ufc.analytics.api.v1.dto.ApiResponse;
import com.ufc.analytics.shared.service.FavoriteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/favorites")
@Tag(name = "Favoritos", description = "Lutadores favoritos do usuário")
public class FavoriteController {
    private final FavoriteService favoriteService;

    public FavoriteController(FavoriteService favoriteService) {
        this.favoriteService = favoriteService;
    }

    @GetMapping
    @Operation(summary = "Lista lutadores favoritos com próxima luta e última luta")
    public ApiResponse<List<FavoriteService.FavoriteDto>> list() {
        return ApiResponse.of(favoriteService.list());
    }

    @PostMapping("/{athletePublicId}/toggle")
    @Operation(summary = "Favorita ou desfavorita um lutador")
    public ApiResponse<Map<String, Object>> toggle(@PathVariable String athletePublicId) {
        boolean favorite = favoriteService.toggle(athletePublicId);
        return ApiResponse.of(Map.of("athletePublicId", athletePublicId, "favorite", favorite));
    }

    public record UpdateFavoriteRequest(String note, @com.fasterxml.jackson.annotation.JsonProperty("notify") Boolean notifyEnabled, Integer priority) {}

    @PutMapping("/{athletePublicId}")
    @Operation(summary = "Atualiza nota, alertas e prioridade do favorito")
    public ApiResponse<FavoriteService.FavoriteDto> update(@PathVariable String athletePublicId,
                                                           @RequestBody UpdateFavoriteRequest request) {
        return ApiResponse.of(favoriteService.update(
                athletePublicId, request.note(), request.notifyEnabled(), request.priority()));
    }
}
