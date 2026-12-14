package com.ufc.analytics.shared.service;

import com.ufc.analytics.modules.cardcreator.domain.UserEventCard;
import com.ufc.analytics.modules.cardcreator.domain.UserEventFight;
import com.ufc.analytics.modules.cardcreator.repository.UserEventCardRepository;
import com.ufc.analytics.shared.domain.Athlete;
import com.ufc.analytics.shared.domain.FightRecord;
import com.ufc.analytics.shared.domain.enums.AthleteStatus;
import com.ufc.analytics.shared.domain.enums.FightResult;
import com.ufc.analytics.shared.exception.ResourceNotFoundException;
import com.ufc.analytics.shared.repository.AthleteRepository;
import com.ufc.analytics.shared.repository.FightRecordRepository;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Matchmaking & booking realism engine (RF-19, RF-20, Section 11-12).
 */
@Service
public class MatchmakingService {
    private final AthleteRepository athleteRepository;
    private final FightRecordRepository fightRecordRepository;
    private final UserEventCardRepository cardRepository;
    private final FightAnalysisService fightAnalysisService;

    public MatchmakingService(AthleteRepository athleteRepository,
                              FightRecordRepository fightRecordRepository,
                              UserEventCardRepository cardRepository,
                              FightAnalysisService fightAnalysisService) {
        this.athleteRepository = athleteRepository;
        this.fightRecordRepository = fightRecordRepository;
        this.cardRepository = cardRepository;
        this.fightAnalysisService = fightAnalysisService;
    }

    @Transactional
    public MatchmakingEvaluation evaluateMatchup(String fighterAPublicId, String fighterBPublicId) {
        if (fighterAPublicId.equals(fighterBPublicId)) {
            throw new IllegalArgumentException("Selecione dois lutadores diferentes.");
        }
        Athlete a = athleteRepository.findByPublicId(fighterAPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Atleta não encontrado: " + fighterAPublicId));
        Athlete b = athleteRepository.findByPublicId(fighterBPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Atleta não encontrado: " + fighterBPublicId));

        List<FightRecord> fa = fightRecordRepository.findByAthletePublicIdOrderByEventDateDesc(a.getPublicId(), PageRequest.of(0, 10));
        List<FightRecord> fb = fightRecordRepository.findByAthletePublicIdOrderByEventDateDesc(b.getPublicId(), PageRequest.of(0, 10));

        return evaluate(a, b, fa, fb);
    }

    @Transactional
    public List<MatchmakingSuggestion> suggestOpponents(String athletePublicId, int limit) {
        Athlete target = athleteRepository.findByPublicId(athletePublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Atleta não encontrado: " + athletePublicId));
        List<FightRecord> targetFights = fightRecordRepository.findByAthletePublicIdOrderByEventDateDesc(
                target.getPublicId(), PageRequest.of(0, 10));

        List<Athlete> candidates = athleteRepository.search(
                null, target.getDivision(), AthleteStatus.ACTIVE, null, null,
                PageRequest.of(0, 40)).getContent();

        List<MatchmakingSuggestion> suggestions = new ArrayList<>();
        for (Athlete cand : candidates) {
            if (cand.getPublicId().equals(target.getPublicId())) continue;
            List<FightRecord> candFights = fightRecordRepository.findByAthletePublicIdOrderByEventDateDesc(
                    cand.getPublicId(), PageRequest.of(0, 10));
            MatchmakingEvaluation ev = evaluate(target, cand, targetFights, candFights);
            suggestions.add(new MatchmakingSuggestion(
                    cand.getPublicId(), cand.getName(), cand.getNickname(), cand.getDivision(),
                    cand.getRankingPosition(), cand.getChampion(),
                    ev.matchmakingScore(), ev.realismScore(), ev.realismLevel(),
                    ev.competitiveBalance(), ev.rankingFit(), ev.interestingFactors()
            ));
        }

        suggestions.sort(Comparator.comparingDouble(MatchmakingSuggestion::matchmakingScore).reversed());
        return suggestions.stream().limit(Math.max(1, Math.min(limit, 25))).toList();
    }

    @Transactional
    public List<CardSuggestion> suggestForCard(String cardPublicId, int limit) {
        UserEventCard card = cardRepository.findDetailedByPublicId(cardPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Card não encontrado: " + cardPublicId));

        Set<String> usedIds = new HashSet<>();
        for (UserEventFight f : card.getFights()) {
            if (f.getFighterA() != null) usedIds.add(f.getFighterA().getPublicId());
            if (f.getFighterB() != null) usedIds.add(f.getFighterB().getPublicId());
        }

        List<Athlete> pool = athleteRepository.search(null, null, AthleteStatus.ACTIVE, null, null,
                PageRequest.of(0, 80)).getContent().stream()
                .filter(a -> !usedIds.contains(a.getPublicId()))
                .filter(a -> a.getDivision() != null && (a.getRankingPosition() != null || Boolean.TRUE.equals(a.getChampion())))
                .toList();

        List<CardSuggestion> suggestions = new ArrayList<>();
        for (int i = 0; i < pool.size(); i++) {
            Athlete a = pool.get(i);
            for (int j = i + 1; j < pool.size(); j++) {
                Athlete b = pool.get(j);
                if (!a.getDivision().equalsIgnoreCase(b.getDivision())) continue;
                MatchmakingEvaluation ev = evaluate(a, b, List.of(), List.of());
                if (ev.matchmakingScore() >= 70.0) {
                    suggestions.add(new CardSuggestion(
                            a.getPublicId(), a.getName(),
                            b.getPublicId(), b.getName(),
                            a.getDivision(), ev.matchmakingScore(), ev.realismLevel(),
                            "Fortalece o card com confronto realista na divisão " + a.getDivision() + "."
                    ));
                }
            }
        }
        suggestions.sort(Comparator.comparingDouble(CardSuggestion::matchmakingScore).reversed());
        return suggestions.stream().limit(Math.max(1, Math.min(limit, 15))).toList();
    }

    private MatchmakingEvaluation evaluate(Athlete a, Athlete b, List<FightRecord> fa, List<FightRecord> fb) {
        List<String> incompatibilities = new ArrayList<>();
        List<String> interesting = new ArrayList<>();

        double divisionFit = (a.getDivision() != null && b.getDivision() != null && a.getDivision().equalsIgnoreCase(b.getDivision()))
                ? 100.0 : 25.0;
        if (divisionFit < 50) {
            incompatibilities.add("Divisões diferentes (" + a.getDivision() + " vs " + b.getDivision() + ").");
        }

        int rankA = Boolean.TRUE.equals(a.getChampion()) ? 0 : (a.getRankingPosition() != null ? a.getRankingPosition() : 18);
        int rankB = Boolean.TRUE.equals(b.getChampion()) ? 0 : (b.getRankingPosition() != null ? b.getRankingPosition() : 18);
        int rankDiff = Math.abs(rankA - rankB);
        double rankingFit = Math.max(10.0, 100.0 - rankDiff * 6.0);
        if (rankDiff > 8) {
            incompatibilities.add("Grande distância no ranking (#" + rankA + " vs #" + rankB + ").");
        } else if (rankDiff <= 3) {
            interesting.add("Posições próximas no ranking favorecem relevância direta na divisão.");
        }

        if (a.getStatus() != AthleteStatus.ACTIVE || b.getStatus() != AthleteStatus.ACTIVE) {
            incompatibilities.add("Ao menos um atleta não está com status ACTIVE.");
        }

        double activityScore = 85.0;
        if (!fa.isEmpty() && fa.get(0).getEventDate() != null) {
            long days = ChronoUnit.DAYS.between(fa.get(0).getEventDate(), LocalDate.now());
            if (days < 45) { activityScore -= 25; incompatibilities.add(a.getName() + " lutou há menos de 45 dias."); }
            else if (days > 540) { activityScore -= 20; incompatibilities.add(a.getName() + " está há mais de 18 meses sem lutar."); }
        }
        if (!fb.isEmpty() && fb.get(0).getEventDate() != null) {
            long days = ChronoUnit.DAYS.between(fb.get(0).getEventDate(), LocalDate.now());
            if (days < 45) { activityScore -= 25; incompatibilities.add(b.getName() + " lutou há menos de 45 dias."); }
            else if (days > 540) { activityScore -= 20; incompatibilities.add(b.getName() + " está há mais de 18 meses sem lutar."); }
        }

        boolean sameStreak = streakDir(fa) != 0 && streakDir(fa) == streakDir(fb);
        double recentForm = sameStreak ? 86.0 : 65.0;
        if (streakDir(fa) > 0 && streakDir(fb) > 0) {
            interesting.add("Ambos vêm de vitória na última luta.");
        }

        FightAnalysisService.FightAnalysisResult analysis = fightAnalysisService.analyzeFight(a.getPublicId(), b.getPublicId(), false, null);
        double balance = analysis.criteria().get("competitiveBalance").score();
        double realism = Math.max(0.0, Math.min(100.0,
                0.35 * divisionFit + 0.30 * rankingFit + 0.20 * activityScore + 0.15 * recentForm));
        double total = Math.round((0.25 * rankingFit + 0.20 * divisionFit + 0.15 * recentForm + 0.20 * realism + 0.20 * balance) * 10.0) / 10.0;

        String level = realism >= 85 ? "MUITO_REALISTA"
                : realism >= 70 ? "REALISTA"
                : realism >= 52 ? "POSSIVEL"
                : realism >= 35 ? "IMPROVAVEL"
                : "MUITO_IMPROVAVEL";

        return new MatchmakingEvaluation(
                a.getPublicId(), b.getPublicId(),
                total, Math.round(realism * 10.0) / 10.0, level,
                rankingFit, divisionFit, recentForm, balance,
                incompatibilities, interesting
        );
    }

    private int streakDir(List<FightRecord> fights) {
        if (fights.isEmpty() || fights.get(0).getResult() == null) return 0;
        if (fights.get(0).getResult() == FightResult.WIN) return 1;
        if (fights.get(0).getResult() == FightResult.LOSS) return -1;
        return 0;
    }

    public record MatchmakingEvaluation(
            String fighterAPublicId, String fighterBPublicId,
            double matchmakingScore, double realismScore, String realismLevel,
            double rankingFit, double divisionFit, double recentForm, double competitiveBalance,
            List<String> incompatibilities, List<String> interestingFactors
    ) {}

    public record MatchmakingSuggestion(
            String opponentPublicId, String opponentName, String nickname, String division,
            Integer rankingPosition, Boolean champion,
            double matchmakingScore, double realismScore, String realismLevel,
            double competitiveBalance, double rankingFit, List<String> reasons
    ) {}

    public record CardSuggestion(
            String fighterAPublicId, String fighterAName,
            String fighterBPublicId, String fighterBName,
            String division, double matchmakingScore, String realismLevel, String rationale
    ) {}
}
