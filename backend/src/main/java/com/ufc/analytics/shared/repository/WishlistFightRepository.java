package com.ufc.analytics.shared.repository;

import com.ufc.analytics.shared.domain.WishlistFight;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WishlistFightRepository extends JpaRepository<WishlistFight, Long> {
    List<WishlistFight> findByOwnerKeyOrderByHypeDescCreatedAtDesc(String ownerKey);
    Optional<WishlistFight> findByPublicId(String publicId);
}
