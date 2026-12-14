package com.ufc.analytics.shared.service;

import com.ufc.analytics.api.v1.dto.ArenaCreateRequest;
import com.ufc.analytics.api.v1.dto.ArenaDto;
import com.ufc.analytics.api.v1.dto.DtoMapper;
import com.ufc.analytics.shared.domain.Arena;
import com.ufc.analytics.shared.domain.DataProvenance;
import com.ufc.analytics.shared.exception.ResourceNotFoundException;
import com.ufc.analytics.shared.repository.ArenaRepository;
import com.ufc.analytics.api.v1.support.SortUtils;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ArenaService {
    private final ArenaRepository arenaRepository;

    public ArenaService(ArenaRepository arenaRepository) {
        this.arenaRepository = arenaRepository;
    }

    private static final Set<String> ALLOWED_SORTS = Set.of("name", "capacity", "ufcEventsCount", "city", "country");

    public Page<ArenaDto> search(String q, int page, int size) {
        return search(q, null, null, page, size, "name", "asc");
    }

    public Page<ArenaDto> search(String q, String country, String city, int page, int size, String sort, String dir) {
        Pageable pageable = SortUtils.buildPageable(page, size, sort, dir, "name", Sort.Direction.ASC, ALLOWED_SORTS);
        return arenaRepository.search(safe(q), safe(country), safe(city), pageable).map(DtoMapper::toDto);
    }

    public ArenaDto getByPublicId(String publicId) {
        Arena arena = arenaRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("Arena não encontrada: " + publicId));
        return DtoMapper.toDto(arena);
    }

    @Transactional
    public ArenaDto create(ArenaCreateRequest req) {
        String city = safe(req.city());
        String country = safe(req.country());
        if (city != null && country != null
                && arenaRepository.existsByNameIgnoreCaseAndCityIgnoreCaseAndCountryIgnoreCase(req.name().trim(), city, country)) {
            throw new IllegalArgumentException("Arena já cadastrada para esta cidade/país.");
        }
        Arena arena = new Arena();
        arena.setPublicId("arn_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
        arena.setName(req.name().trim());
        arena.setCity(city);
        arena.setCountry(country);
        arena.setCapacity(req.capacity());
        arena.setStructure(safe(req.structure()));
        arena.setUfcEventsCount(req.ufcEventsCount());
        arena.setProvenance(new DataProvenance("cadastro-manual", null, Instant.now(), null));
        arena.setUpdatedAt(Instant.now());
        return DtoMapper.toDto(arenaRepository.save(arena));
    }

    private String safe(String v) {
        if (v == null) return null;
        String t = v.trim();
        return t.isEmpty() ? null : t;
    }
}
