package com.ufc.analytics.shared.service;

import com.ufc.analytics.modules.cardcreator.repository.UserEventCardRepository;
import com.ufc.analytics.shared.domain.Athlete;
import com.ufc.analytics.shared.repository.AthleteCareerStatRepository;
import com.ufc.analytics.shared.repository.AthleteRepository;
import com.ufc.analytics.shared.repository.AthleteValenceRepository;
import com.ufc.analytics.shared.repository.FightRecordRepository;
import com.ufc.analytics.shared.repository.FightRoundStatRepository;
import com.ufc.analytics.shared.repository.RankingEntryRepository;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Enforces the organization eligibility rule: keep only athletes who have fought
 * in the UFC or in Dana White's Contender Series (DWCS).
 */
@Service
public class AthleteEligibilityService {
    private final AthleteRepository athleteRepository;
    private final FightRecordRepository fightRecordRepository;
    private final FightRoundStatRepository roundStatRepository;
    private final RankingEntryRepository rankingEntryRepository;
    private final AthleteCareerStatRepository careerStatRepository;
    private final AthleteValenceRepository valenceRepository;
    private final UserEventCardRepository cardRepository;

    public AthleteEligibilityService(AthleteRepository athleteRepository,
                                     FightRecordRepository fightRecordRepository,
                                     FightRoundStatRepository roundStatRepository,
                                     RankingEntryRepository rankingEntryRepository,
                                     AthleteCareerStatRepository careerStatRepository,
                                     AthleteValenceRepository valenceRepository,
                                     UserEventCardRepository cardRepository) {
        this.athleteRepository = athleteRepository;
        this.fightRecordRepository = fightRecordRepository;
        this.roundStatRepository = roundStatRepository;
        this.rankingEntryRepository = rankingEntryRepository;
        this.careerStatRepository = careerStatRepository;
        this.valenceRepository = valenceRepository;
        this.cardRepository = cardRepository;
    }

    @Transactional
    public Map<String, Object> cleanupIneligibleAthletes(boolean dryRun) {
        Set<Long> eligibleIds = new HashSet<>(fightRecordRepository.findEligibleAthleteIds());
        Set<Long> protectedIds = new HashSet<>(cardRepository.findReferencedAthleteIds());

        List<Athlete> all = athleteRepository.findAll();
        List<Long> toRemoveIds = all.stream()
                .filter(a -> !eligibleIds.contains(a.getId()) && !protectedIds.contains(a.getId()))
                .map(Athlete::getId)
                .toList();

        List<String> sample = all.stream()
                .filter(a -> !eligibleIds.contains(a.getId()) && !protectedIds.contains(a.getId()))
                .limit(15)
                .map(a -> a.getPublicId() + " (" + a.getName() + ")")
                .toList();

        if (!dryRun && !toRemoveIds.isEmpty()) {
            // Batch in chunks of 500 to avoid SQL IN-clause limits
            for (int i = 0; i < toRemoveIds.size(); i += 500) {
                List<Long> chunk = toRemoveIds.subList(i, Math.min(i + 500, toRemoveIds.size()));
                roundStatRepository.deleteByAthleteIds(chunk);
                fightRecordRepository.deleteByAthleteIds(chunk);
                rankingEntryRepository.deleteByAthleteIds(chunk);
                careerStatRepository.deleteByAthleteIds(chunk);
                valenceRepository.deleteByAthleteIds(chunk);
                athleteRepository.deleteAllByIdInBatch(chunk);
            }
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("dryRun", dryRun);
        out.put("totalBefore", all.size());
        out.put("eligibleCount", eligibleIds.size());
        out.put("ineligibleRemovedOrPending", toRemoveIds.size());
        out.put("protectedInUserCards", protectedIds.size());
        out.put("sample", sample);
        return out;
    }
}
