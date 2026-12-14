package com.ufc.analytics.modules.cardcreator.service;

import com.ufc.analytics.api.v1.dto.DtoMapper;
import com.ufc.analytics.api.v1.dto.EventCardDto;
import com.ufc.analytics.api.v1.support.SortUtils;
import com.ufc.analytics.modules.cardcreator.domain.UserEventCard;
import com.ufc.analytics.modules.cardcreator.domain.UserEventFight;
import com.ufc.analytics.modules.cardcreator.repository.UserEventCardRepository;
import com.ufc.analytics.shared.domain.Arena;
import com.ufc.analytics.shared.domain.Athlete;
import com.ufc.analytics.shared.domain.enums.FightType;
import com.ufc.analytics.shared.exception.ResourceNotFoundException;
import com.ufc.analytics.shared.repository.ArenaRepository;
import com.ufc.analytics.shared.repository.AthleteRepository;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class EventCardService {
    private final UserEventCardRepository cardRepository;
    private final AthleteRepository athleteRepository;
    private final ArenaRepository arenaRepository;
    private final CardVersioningService versioningService;

    public EventCardService(UserEventCardRepository cardRepository,
                            AthleteRepository athleteRepository,
                            ArenaRepository arenaRepository,
                            CardVersioningService versioningService) {
        this.cardRepository = cardRepository;
        this.athleteRepository = athleteRepository;
        this.arenaRepository = arenaRepository;
        this.versioningService = versioningService;
    }

    private static final Set<String> ALLOWED_SORTS = Set.of("updatedAt", "createdAt", "eventDate", "name");

    @Transactional(readOnly = true)
    public Page<EventCardDto> list(int page, int size) {
        return search(null, null, page, size, "updatedAt", "desc");
    }

    @Transactional(readOnly = true)
    public Page<EventCardDto> search(String q, FightType type, int page, int size, String sort, String dir) {
        Pageable pageable = SortUtils.buildPageable(page, size, sort, dir, "updatedAt", Sort.Direction.DESC, ALLOWED_SORTS);
        return cardRepository.search(safe(q), type, pageable).map(this::toDto);
    }

    @Transactional(readOnly = true)
    public EventCardDto get(String publicId) {
        return toDto(findDetailed(publicId));
    }

    public EventCardDto create(EventCardDto.UpsertRequest req) {
        UserEventCard card = new UserEventCard();
        card.setPublicId("card_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
        card.setCreatedAt(Instant.now());
        apply(card, req, false);
        EventCardDto dto = toDto(cardRepository.save(card));
        versioningService.captureSnapshot(dto, "Versão inicial criada.");
        return dto;
    }

    public EventCardDto update(String publicId, EventCardDto.UpsertRequest req) {
        UserEventCard card = findDetailed(publicId);
        apply(card, req, true);
        EventCardDto dto = toDto(cardRepository.save(card));
        versioningService.captureSnapshot(dto, "Card atualizado para versão " + dto.version() + " (análises recalculadas).");
        return dto;
    }

    public void delete(String publicId) {
        UserEventCard card = cardRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("Card não encontrado: " + publicId));
        versioningService.deleteAllForCard(publicId);
        cardRepository.delete(card);
    }

    private void apply(UserEventCard card, EventCardDto.UpsertRequest req, boolean bumpVersion) {
        card.setName(req.name().trim());
        card.setType(req.type());
        card.setEventDate(req.eventDate());
        card.setCountry(safe(req.country()));
        card.setCity(safe(req.city()));
        card.setNotes(safe(req.notes()));
        card.setArena(resolveArena(req.arenaPublicId()));
        if (bumpVersion) card.setVersion((card.getVersion() == null ? 1 : card.getVersion()) + 1);
        card.setUpdatedAt(Instant.now());

        card.getFights().clear();
        if (req.fights() != null) {
            Set<Integer> orders = new HashSet<>();
            List<EventCardDto.FightRequest> fights = req.fights();
            for (EventCardDto.FightRequest fr : fights) {
                if (!orders.add(fr.orderIndex())) {
                    throw new IllegalArgumentException("orderIndex duplicado: " + fr.orderIndex());
                }
                if (fr.fighterAPublicId().equals(fr.fighterBPublicId())) {
                    throw new IllegalArgumentException("Uma luta deve ter dois lutadores diferentes.");
                }
                Athlete a = athlete(fr.fighterAPublicId());
                Athlete b = athlete(fr.fighterBPublicId());
                UserEventFight fight = new UserEventFight();
                fight.setPublicId("cft_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
                fight.setEventCard(card);
                fight.setFighterA(a);
                fight.setFighterB(b);
                fight.setBoutType(fr.boutType());
                fight.setOrderIndex(fr.orderIndex());
                fight.setScheduledRounds(fr.scheduledRounds());
                fight.setDivision(safe(fr.division()));
                fight.setTitleFight(fr.titleFight());
                fight.setInterimTitle(fr.interimTitle());
                fight.setFightStatus(safe(fr.fightStatus()));
                fight.setIsBackup(fr.isBackup());
                fight.setBackupPriority(safe(fr.backupPriority()));
                card.getFights().add(fight);
            }
        }
    }

    private Arena resolveArena(String publicId) {
        if (publicId == null || publicId.isBlank()) return null;
        return arenaRepository.findByPublicId(publicId.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Arena não encontrada: " + publicId));
    }

    private Athlete athlete(String publicId) {
        return athleteRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("Atleta não encontrado: " + publicId));
    }

    private UserEventCard findDetailed(String publicId) {
        return cardRepository.findDetailedByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("Card não encontrado: " + publicId));
    }

    private String safe(String v) {
        if (v == null) return null;
        String t = v.trim();
        return t.isEmpty() ? null : t;
    }

    private EventCardDto toDto(UserEventCard c) {
        List<EventCardDto.FightDto> fights = c.getFights() == null ? List.of() : c.getFights().stream()
                .map(f -> new EventCardDto.FightDto(
                        f.getPublicId(), f.getBoutType(), f.getOrderIndex(), f.getScheduledRounds(),
                        f.getDivision(), f.getTitleFight(), f.getInterimTitle(),
                        f.getFightStatus(), f.getIsBackup(), f.getBackupPriority(),
                        DtoMapper.toDto(f.getFighterA()), DtoMapper.toDto(f.getFighterB())))
                .toList();
        return new EventCardDto(
                c.getPublicId(), c.getName(), c.getType(), c.getEventDate(), c.getCountry(), c.getCity(),
                c.getArena() != null ? c.getArena().getPublicId() : null,
                c.getArena() != null ? c.getArena().getName() : null,
                c.getNotes(), c.getVersion(), c.getCreatedAt(), c.getUpdatedAt(), fights
        );
    }
}
