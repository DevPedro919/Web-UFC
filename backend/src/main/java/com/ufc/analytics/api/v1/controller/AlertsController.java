package com.ufc.analytics.api.v1.controller;

import com.ufc.analytics.api.v1.dto.ApiResponse;
import com.ufc.analytics.shared.repository.WishlistFightRepository;
import com.ufc.analytics.shared.service.FavoriteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/**
 * In-site alerts computed from what Pedro already follows:
 * favorites with a booked fight, wishlist fights announced,
 * and favorites who are current champions.
 */
@RestController
@RequestMapping("/api/v1/alerts")
@Tag(name = "Alertas", description = "Alertas de favoritos e lutas aguardadas")
public class AlertsController {
    private final FavoriteService favoriteService;
    private final WishlistFightRepository wishlist;

    public AlertsController(FavoriteService favoriteService, WishlistFightRepository wishlist) {
        this.favoriteService = favoriteService;
        this.wishlist = wishlist;
    }

    @GetMapping
    @Transactional(readOnly = true)
    @Operation(summary = "Alertas atuais ordenados por urgência")
    public ApiResponse<List<Map<String, Object>>> alerts() {
        List<Map<String, Object>> out = new ArrayList<>();
        LocalDate today = LocalDate.now();

        for (FavoriteService.FavoriteDto f : favoriteService.list()) {
            if (f.nextFightDate() != null) {
                long days = ChronoUnit.DAYS.between(today, f.nextFightDate());
                Map<String, Object> a = new LinkedHashMap<>();
                a.put("type", days <= 7 ? "FAVORITE_FIGHT_SOON" : "FAVORITE_FIGHT");
                a.put("icon", days <= 7 ? "🔥" : "⭐");
                a.put("title", f.name() + " tem luta marcada");
                a.put("detail", "vs " + f.nextOpponent() + " · " + f.nextFightEvent()
                        + " · " + f.nextFightDate() + (days >= 0 ? " (em " + days + " dias)" : ""));
                a.put("date", f.nextFightDate().toString());
                a.put("daysUntil", days);
                a.put("photoUrl", f.photoUrl());
                a.put("fighterName", f.name());
                a.put("link", "/favorites");
                out.add(a);
            }
            if (f.champion()) {
                Map<String, Object> a = new LinkedHashMap<>();
                a.put("type", "FAVORITE_CHAMPION");
                a.put("icon", "🏆");
                a.put("title", f.name() + " é campeão atual");
                a.put("detail", f.division() + " · veja a linha do tempo do cinturão");
                a.put("date", today.toString());
                a.put("daysUntil", 999L);
                a.put("photoUrl", f.photoUrl());
                a.put("fighterName", f.name());
                a.put("link", "/belts");
                out.add(a);
            }
        }

        wishlist.findByOwnerKeyOrderByHypeDescCreatedAtDesc("local").forEach(w -> {
            if ("ANUNCIADA".equals(w.getStatus())) {
                Map<String, Object> a = new LinkedHashMap<>();
                a.put("type", "WISHLIST_ANNOUNCED");
                a.put("icon", "📣");
                a.put("title", "Luta aguardada anunciada!");
                a.put("detail", w.getFighterAName() + " vs " + w.getFighterBName()
                        + " · hype " + w.getHype() + "/5");
                a.put("date", today.toString());
                a.put("daysUntil", 0L);
                a.put("fighterName", w.getFighterAName());
                a.put("link", "/wishlist");
                out.add(a);
            }
        });

        out.sort(Comparator.comparingLong(a -> ((Number) a.get("daysUntil")).longValue()));
        return ApiResponse.of(out);
    }
}
