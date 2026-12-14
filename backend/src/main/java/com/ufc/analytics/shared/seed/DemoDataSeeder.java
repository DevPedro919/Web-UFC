package com.ufc.analytics.shared.seed;

import com.ufc.analytics.shared.domain.Arena;
import com.ufc.analytics.shared.domain.Athlete;
import com.ufc.analytics.shared.domain.AthleteValence;
import com.ufc.analytics.shared.domain.DataProvenance;
import com.ufc.analytics.shared.domain.FightRecord;
import com.ufc.analytics.shared.domain.RankingEntry;
import com.ufc.analytics.shared.domain.RealEvent;
import com.ufc.analytics.shared.domain.enums.AthleteStatus;
import com.ufc.analytics.shared.domain.enums.FightMethod;
import com.ufc.analytics.shared.domain.enums.FightResult;
import com.ufc.analytics.shared.domain.enums.RankingType;
import com.ufc.analytics.shared.domain.enums.ValenceLevelConfidence;
import com.ufc.analytics.shared.repository.ArenaRepository;
import com.ufc.analytics.shared.repository.AthleteRepository;
import com.ufc.analytics.shared.repository.AthleteValenceRepository;
import com.ufc.analytics.shared.repository.FightRecordRepository;
import com.ufc.analytics.shared.repository.RankingEntryRepository;
import com.ufc.analytics.shared.repository.RealEventRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DemoDataSeeder {

    @Bean
    CommandLineRunner seedDemoData(AthleteRepository athletes, FightRecordRepository fights,
                                   AthleteValenceRepository valences, RankingEntryRepository rankings,
                                   ArenaRepository arenas, RealEventRepository realEvents) {
        return args -> {
            if (athletes.count() > 0) return; // avoid duplicating seeded or imported athletes
            Instant now = Instant.now();
            DataProvenance prov = new DataProvenance("seed-demo-ufcstats", "https://www.ufcstats.com", now, now);

            Athlete alex = athlete("ath_pereira", "Alex Pereira", "Poatan", "Brasil", LocalDate.of(1987,7,7),
                    "188.0","93.0","203.0","Light Heavyweight","Orthodox", AthleteStatus.ACTIVE, 12,3,0,0, true,false, null, prov);
            Athlete jiri = athlete("ath_prochazka", "Jiri Prochazka", "BJP", "Tchéquia", LocalDate.of(1992,10,14),
                    "193.0","93.0","203.0","Light Heavyweight","Orthodox", AthleteStatus.ACTIVE, 31,5,1,0, false,true, 1, prov);
            Athlete islam = athlete("ath_makhachev", "Islam Makhachev", null, "Rússia", LocalDate.of(1991,10,27),
                    "178.0","70.3","178.0","Lightweight","Southpaw", AthleteStatus.ACTIVE, 27,1,0,0, true,false, null, prov);
            Athlete charles = athlete("ath_oliveira", "Charles Oliveira", "Do Bronx", "Brasil", LocalDate.of(1989,10,17),
                    "178.0","70.3","188.0","Lightweight","Orthodox", AthleteStatus.ACTIVE, 35,10,0,1, false,true, 2, prov);
            athletes.save(alex); athletes.save(jiri); athletes.save(islam); athletes.save(charles);

            fights.save(fight(alex, "Jiri Prochazka", "UFC 303", LocalDate.of(2024,6,29), "Light Heavyweight", FightResult.WIN, FightMethod.TECHNICAL_KNOCKOUT, 2, "0:13", true, prov));
            fights.save(fight(alex, "Jamahal Hill", "UFC 300", LocalDate.of(2024,4,13), "Light Heavyweight", FightResult.WIN, FightMethod.KNOCKOUT, 1, "3:14", true, prov));
            fights.save(fight(alex, "Jiri Prochazka", "UFC 295", LocalDate.of(2023,11,11), "Light Heavyweight", FightResult.WIN, FightMethod.TECHNICAL_KNOCKOUT, 2, "4:08", true, prov));
            fights.save(fight(alex, "Jan Blachowicz", "UFC 291", LocalDate.of(2023,7,29), "Light Heavyweight", FightResult.WIN, FightMethod.DECISION_SPLIT, 3, "5:00", true, prov));
            fights.save(fight(alex, "Israel Adesanya", "UFC 287", LocalDate.of(2023,4,8), "Middleweight", FightResult.LOSS, FightMethod.KNOCKOUT, 2, "4:21", true, prov));

            fights.save(fight(jiri, "Alex Pereira", "UFC 303", LocalDate.of(2024,6,29), "Light Heavyweight", FightResult.LOSS, FightMethod.TECHNICAL_KNOCKOUT, 2, "0:13", true, prov));
            fights.save(fight(jiri, "Aleksandar Rakic", "UFC 300", LocalDate.of(2024,4,13), "Light Heavyweight", FightResult.WIN, FightMethod.TECHNICAL_KNOCKOUT, 2, "3:17", true, prov));
            fights.save(fight(jiri, "Alex Pereira", "UFC 295", LocalDate.of(2023,11,11), "Light Heavyweight", FightResult.LOSS, FightMethod.TECHNICAL_KNOCKOUT, 2, "4:08", true, prov));
            fights.save(fight(jiri, "Glover Teixeira", "UFC 275", LocalDate.of(2022,6,12), "Light Heavyweight", FightResult.WIN, FightMethod.SUBMISSION, 5, "4:32", true, prov));
            fights.save(fight(jiri, "Dominick Reyes", "UFC on ESPN 23", LocalDate.of(2021,5,1), "Light Heavyweight", FightResult.WIN, FightMethod.KNOCKOUT, 2, "4:29", true, prov));

            fights.save(fight(islam, "Dustin Poirier", "UFC 302", LocalDate.of(2024,6,1), "Lightweight", FightResult.WIN, FightMethod.SUBMISSION, 5, "2:42", true, prov));
            fights.save(fight(islam, "Charles Oliveira", "UFC 280", LocalDate.of(2022,10,22), "Lightweight", FightResult.WIN, FightMethod.SUBMISSION, 2, "3:16", true, prov));
            fights.save(fight(islam, "Alexander Volkanovski", "UFC 284", LocalDate.of(2023,2,12), "Lightweight", FightResult.WIN, FightMethod.DECISION_UNANIMOUS, 5, "5:00", true, prov));
            fights.save(fight(islam, "Alexander Volkanovski", "UFC 294", LocalDate.of(2023,10,21), "Lightweight", FightResult.WIN, FightMethod.KNOCKOUT, 1, "3:06", true, prov));
            fights.save(fight(islam, "Dan Hooker", "UFC 267", LocalDate.of(2021,10,30), "Lightweight", FightResult.WIN, FightMethod.SUBMISSION, 1, "2:25", true, prov));

            fights.save(fight(charles, "Arman Tsarukyan", "UFC 300", LocalDate.of(2024,4,13), "Lightweight", FightResult.LOSS, FightMethod.DECISION_SPLIT, 3, "5:00", true, prov));
            fights.save(fight(charles, "Beneil Dariush", "UFC 289", LocalDate.of(2023,6,10), "Lightweight", FightResult.WIN, FightMethod.TECHNICAL_KNOCKOUT, 1, "4:10", true, prov));
            fights.save(fight(charles, "Islam Makhachev", "UFC 280", LocalDate.of(2022,10,22), "Lightweight", FightResult.LOSS, FightMethod.SUBMISSION, 2, "3:16", true, prov));
            fights.save(fight(charles, "Justin Gaethje", "UFC 274", LocalDate.of(2022,5,7), "Lightweight", FightResult.WIN, FightMethod.SUBMISSION, 1, "3:22", true, prov));
            fights.save(fight(charles, "Dustin Poirier", "UFC 269", LocalDate.of(2021,12,11), "Lightweight", FightResult.WIN, FightMethod.SUBMISSION, 3, "1:02", true, prov));

            valences.save(valence(alex, 82, 92, 45, 40, 70, 78, 72, 98, ValenceLevelConfidence.MEDIUM, "v0.1-demo", "demo-rules", now, "Valência estimada por regras (demo)."));
            valences.save(valence(jiri, 74, 86, 55, 58, 62, 85, 60, 90, ValenceLevelConfidence.MEDIUM, "v0.1-demo", "demo-rules", now, "Valência estimada por regras (demo)."));
            valences.save(valence(islam, 72, 70, 96, 88, 90, 90, 78, 68, ValenceLevelConfidence.MEDIUM, "v0.1-demo", "demo-rules", now, "Valência estimada por regras (demo)."));
            valences.save(valence(charles, 74, 84, 70, 97, 62, 82, 60, 72, ValenceLevelConfidence.MEDIUM, "v0.1-demo", "demo-rules", now, "Valência estimada por regras (demo)."));

            rankings.save(ranking(alex, RankingType.DIVISION, "Light Heavyweight", null, true, false, LocalDate.of(2024,6,30), prov));
            rankings.save(ranking(jiri, RankingType.DIVISION, "Light Heavyweight", 1, false, true, LocalDate.of(2024,6,30), prov));
            rankings.save(ranking(islam, RankingType.DIVISION, "Lightweight", null, true, false, LocalDate.of(2024,6,30), prov));
            rankings.save(ranking(charles, RankingType.DIVISION, "Lightweight", 2, false, true, LocalDate.of(2024,6,30), prov));

            Arena tmobile = arenas.save(arena("arn_tmobile", "T-Mobile Arena", "Las Vegas", "Estados Unidos", 20000, "Arena indoor multiuso", 30, prov));
            Arena msg = arenas.save(arena("arn_msg", "Madison Square Garden", "New York", "Estados Unidos", 20789, "Arena indoor histórica", 10, prov));
            arenas.save(arena("arn_ufcpi", "UFC Apex", "Las Vegas", "Estados Unidos", 1000, "Centro de eventos UFC", 100, prov));

            realEvents.save(realEvent("evt_ufc303", "UFC 303: Pereira vs. Procházka 2", LocalDate.of(2024,6,29), "Las Vegas", "Estados Unidos", tmobile, prov));
            realEvents.save(realEvent("evt_ufc300", "UFC 300: Pereira vs. Hill", LocalDate.of(2024,4,13), "Las Vegas", "Estados Unidos", tmobile, prov));
            realEvents.save(realEvent("evt_ufc295", "UFC 295: Procházka vs. Pereira", LocalDate.of(2023,11,11), "New York", "Estados Unidos", msg, prov));
        };
    }

    private Athlete athlete(String pid, String name, String nick, String nat, LocalDate birth, String h, String w, String r,
                            String div, String stance, AthleteStatus status, Integer wins, Integer losses, Integer draws, Integer nc,
                            Boolean champ, Boolean former, Integer rank, DataProvenance prov) {
        Athlete a = new Athlete();
        a.setPublicId(pid); a.setName(name); a.setNickname(nick); a.setNationality(nat); a.setBirthDate(birth);
        a.setHeightCm(new BigDecimal(h)); a.setWeightKg(new BigDecimal(w)); a.setReachCm(new BigDecimal(r));
        a.setDivision(div); a.setStance(stance); a.setStatus(status);
        a.setWins(wins); a.setLosses(losses); a.setDraws(draws); a.setNoContests(nc);
        a.setChampion(champ); a.setFormerChampion(former); a.setRankingPosition(rank);
        a.setProvenance(prov);
        return a;
    }

    private FightRecord fight(Athlete a, String opp, String event, LocalDate date, String div, FightResult res, FightMethod method,
                              int round, String time, boolean ufc, DataProvenance prov) {
        FightRecord f = new FightRecord();
        f.setPublicId("fgt_" + a.getPublicId() + "_" + Math.abs((opp + date).hashCode()));
        f.setAthlete(a); f.setOpponentName(opp); f.setEventName(event); f.setEventDate(date); f.setDivision(div);
        f.setResult(res); f.setMethod(method); f.setRoundEnded(round); f.setTimeEnded(time); f.setIsUfcFight(ufc);
        f.setSourceName(prov.getSourceName()); f.setSourceUrl(prov.getSourceUrl()); f.setCollectedAt(prov.getCollectedAt()); f.setValidatedAt(prov.getValidatedAt());
        return f;
    }

    private AthleteValence valence(Athlete a, int box, int muay, int wr, int bjj, int td, int sta, int def, int ko,
                                   ValenceLevelConfidence conf, String meth, String model, Instant at, String notes) {
        AthleteValence v = new AthleteValence();
        v.setAthlete(a); v.setBoxing(box); v.setMuayThai(muay); v.setWrestling(wr); v.setJiuJitsu(bjj);
        v.setTakedownDefense(td); v.setStamina(sta); v.setStrikingDefense(def); v.setKnockoutPower(ko);
        v.setConfidence(conf); v.setMethodologyVersion(meth); v.setModelVersion(model); v.setCalculatedAt(at); v.setNotes(notes);
        return v;
    }

    private RankingEntry ranking(Athlete a, RankingType type, String div, Integer pos, Boolean champ, Boolean former, LocalDate date, DataProvenance prov) {
        RankingEntry r = new RankingEntry();
        r.setAthlete(a); r.setType(type); r.setDivision(div); r.setPosition(pos); r.setChampion(champ); r.setFormerChampion(former);
        r.setEffectiveDate(date); r.setSourceName(prov.getSourceName()); r.setSourceUrl(prov.getSourceUrl()); r.setCollectedAt(prov.getCollectedAt()); r.setValidatedAt(prov.getValidatedAt());
        return r;
    }

    private Arena arena(String id, String name, String city, String country, Integer cap, String structure, Integer count, DataProvenance prov) {
        Arena a = new Arena();
        a.setPublicId(id); a.setName(name); a.setCity(city); a.setCountry(country); a.setCapacity(cap); a.setStructure(structure); a.setUfcEventsCount(count);
        a.setProvenance(prov); a.setUpdatedAt(prov.getCollectedAt());
        return a;
    }

    private RealEvent realEvent(String id, String name, LocalDate date, String city, String country, Arena arena, DataProvenance prov) {
        RealEvent e = new RealEvent();
        e.setPublicId(id); e.setName(name); e.setEventDate(date); e.setCity(city); e.setCountry(country); e.setArena(arena);
        e.setSourceName(prov.getSourceName()); e.setSourceUrl(prov.getSourceUrl()); e.setCollectedAt(prov.getCollectedAt()); e.setValidatedAt(prov.getValidatedAt());
        return e;
    }
}

