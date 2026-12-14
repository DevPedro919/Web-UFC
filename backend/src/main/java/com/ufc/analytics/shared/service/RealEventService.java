package com.ufc.analytics.shared.service;

import com.ufc.analytics.api.v1.dto.ApiResponse;
import com.ufc.analytics.api.v1.dto.RealEventDto;
import com.ufc.analytics.api.v1.support.SortUtils;
import com.ufc.analytics.shared.exception.ResourceNotFoundException;
import com.ufc.analytics.shared.repository.RealEventRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class RealEventService {
    private static final Set<String> ALLOWED_SORTS = Set.of("eventDate", "name", "country", "city");
    private final RealEventRepository realEventRepository;

    public RealEventService(RealEventRepository realEventRepository) {
        this.realEventRepository = realEventRepository;
    }

    public Page<RealEventDto> list(int page, int size) {
        return search(null, null, null, null, null, page, size, "eventDate", "desc");
    }

    public Page<RealEventDto> search(String q, String country, String city,
                                     LocalDate fromDate, LocalDate toDate,
                                     int page, int size, String sort, String dir) {
        Pageable pageable = SortUtils.buildPageable(page, size, sort, dir, "eventDate", Sort.Direction.DESC, ALLOWED_SORTS);
        return realEventRepository.search(safe(q), safe(country), safe(city), fromDate, toDate, pageable)
                .map(this::toDto);
    }

    public RealEventDto getByPublicId(String publicId) {
        return realEventRepository.findByPublicId(publicId).map(this::toDto)
                .orElseThrow(() -> new ResourceNotFoundException("Evento não encontrado: " + publicId));
    }

    public List<RealEventDto> byArena(String arenaPublicId) {
        return realEventRepository.findByArenaPublicIdOrderByEventDateDesc(arenaPublicId).stream().map(this::toDto).toList();
    }

    public List<RealEventDto> byCity(String city, String country) {
        if (city == null || city.isBlank()) return List.of();
        List<com.ufc.analytics.shared.domain.RealEvent> events = (country != null && !country.isBlank())
                ? realEventRepository.findByCityIgnoreCaseAndCountryIgnoreCaseOrderByEventDateDesc(city.trim(), country.trim())
                : realEventRepository.findByCityIgnoreCaseOrderByEventDateDesc(city.trim());
        if (events.isEmpty() && country != null && !country.isBlank()) {
            events = realEventRepository.findByCityIgnoreCaseOrderByEventDateDesc(city.trim());
        }
        return events.stream().map(this::toDto).toList();
    }

    public List<LocationHistoryDto> locationSummary() {
        return realEventRepository.locationSummary().stream()
                .map(row -> new LocationHistoryDto(
                        (String) row[0],
                        (String) row[1],
                        ((Number) row[2]).longValue(),
                        (LocalDate) row[3],
                        (LocalDate) row[4]
                ))
                .toList();
    }

    public record LocationHistoryDto(String country, String city, long eventsCount, LocalDate firstEventDate, LocalDate lastEventDate) {}

    private String safe(String v) {
        if (v == null) return null;
        String t = v.trim();
        return t.isEmpty() ? null : t;
    }

    private RealEventDto toDto(com.ufc.analytics.shared.domain.RealEvent e) {
        return new RealEventDto(
                e.getPublicId(), e.getName(), e.getEventDate(), e.getCity(), e.getCountry(),
                e.getArena() != null ? e.getArena().getPublicId() : null,
                e.getArena() != null ? e.getArena().getName() : null,
                new ApiResponse.ProvenanceDto(e.getSourceName(), e.getSourceUrl(), e.getCollectedAt(), e.getValidatedAt())
        );
    }
}
