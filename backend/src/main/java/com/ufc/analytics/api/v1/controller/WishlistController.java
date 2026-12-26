package com.ufc.analytics.api.v1.controller;

import com.ufc.analytics.api.v1.dto.ApiResponse;
import com.ufc.analytics.shared.domain.UpcomingFight;
import com.ufc.analytics.shared.domain.WishlistFight;
import com.ufc.analytics.shared.repository.UpcomingFightRepository;
import com.ufc.analytics.shared.repository.WishlistFightRepository;
import com.ufc.analytics.shared.service.FightDedupeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/wishlist")
@Tag(name = "Lutas Mais Aguardadas", description = "Wishlist de lutas dos sonhos (2027)")
public class WishlistController {
    private final WishlistFightRepository repository;
    private final UpcomingFightRepository upcomingFightRepository;

    public WishlistController(WishlistFightRepository repository, UpcomingFightRepository upcomingFightRepository) {
        this.repository = repository;
        this.upcomingFightRepository = upcomingFightRepository;
    }

    public record WishlistRequest(String fighterAPublicId, String fighterAName,
                                  String fighterBPublicId, String fighterBName,
                                  String division, Integer hype, String status, String note) {}

    @GetMapping
    @Operation(summary = "Lista lutas aguardadas (detecta se já foram anunciadas)")
    @Transactional
    public ApiResponse<List<Map<String, Object>>> list() {
        List<UpcomingFight> upcoming = upcomingFightRepository.findAll();
        List<Map<String, Object>> out = repository.findByOwnerKeyOrderByHypeDescCreatedAtDesc("local").stream()
                .map(w -> {
                    if ("SONHO".equals(w.getStatus()) && isAnnounced(w, upcoming)) {
                        w.setStatus("ANUNCIADA");
                        w.setUpdatedAt(Instant.now());
                        repository.save(w);
                    }
                    return toMap(w);
                }).toList();
        return ApiResponse.of(out);
    }

    @PostMapping
    @Operation(summary = "Adiciona luta dos sonhos")
    public ApiResponse<Map<String, Object>> create(@RequestBody WishlistRequest req) {
        WishlistFight w = new WishlistFight();
        w.setPublicId(UUID.randomUUID().toString());
        apply(w, req);
        return ApiResponse.of(toMap(repository.save(w)));
    }

    @PutMapping("/{publicId}")
    @Operation(summary = "Atualiza hype/status/nota")
    public ApiResponse<Map<String, Object>> update(@PathVariable String publicId, @RequestBody WishlistRequest req) {
        WishlistFight w = repository.findByPublicId(publicId)
                .orElseThrow(() -> new IllegalArgumentException("Luta não encontrada: " + publicId));
        apply(w, req);
        w.setUpdatedAt(Instant.now());
        return ApiResponse.of(toMap(repository.save(w)));
    }

    @DeleteMapping("/{publicId}")
    @Operation(summary = "Remove da wishlist")
    public ApiResponse<Map<String, Object>> delete(@PathVariable String publicId) {
        repository.findByPublicId(publicId).ifPresent(repository::delete);
        return ApiResponse.of(Map.of("deleted", true));
    }

    private void apply(WishlistFight w, WishlistRequest req) {
        if (req.fighterAName() != null) w.setFighterAName(req.fighterAName());
        if (req.fighterBName() != null) w.setFighterBName(req.fighterBName());
        w.setFighterAPublicId(req.fighterAPublicId());
        w.setFighterBPublicId(req.fighterBPublicId());
        if (req.division() != null) w.setDivision(req.division());
        if (req.hype() != null) w.setHype(Math.max(1, Math.min(5, req.hype())));
        if (req.status() != null) w.setStatus(req.status());
        if (req.note() != null) w.setNote(req.note());
    }

    private boolean isAnnounced(WishlistFight w, List<UpcomingFight> upcoming) {
        String a = FightDedupeService.normalize(w.getFighterAName());
        String b = FightDedupeService.normalize(w.getFighterBName());
        for (UpcomingFight u : upcoming) {
            String ua = FightDedupeService.normalize(u.getFighterAName());
            String ub = FightDedupeService.normalize(u.getFighterBName());
            if ((a.equals(ua) && b.equals(ub)) || (a.equals(ub) && b.equals(ua))) return true;
        }
        return false;
    }

    private Map<String, Object> toMap(WishlistFight w) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("publicId", w.getPublicId());
        m.put("fighterAPublicId", w.getFighterAPublicId());
        m.put("fighterAName", w.getFighterAName());
        m.put("fighterBPublicId", w.getFighterBPublicId());
        m.put("fighterBName", w.getFighterBName());
        m.put("division", w.getDivision());
        m.put("hype", w.getHype());
        m.put("status", w.getStatus());
        m.put("note", w.getNote());
        m.put("createdAt", w.getCreatedAt() != null ? w.getCreatedAt().toString() : null);
        return m;
    }
}
