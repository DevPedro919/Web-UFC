package com.ufc.analytics.modules.cardcreator.repository;

import com.ufc.analytics.modules.cardcreator.domain.UserEventCardVersion;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserEventCardVersionRepository extends JpaRepository<UserEventCardVersion, Long> {
    List<UserEventCardVersion> findByCardPublicIdOrderByVersionNumberDesc(String cardPublicId);
    Optional<UserEventCardVersion> findByCardPublicIdAndVersionNumber(String cardPublicId, Integer versionNumber);
    void deleteByCardPublicId(String cardPublicId);
}
