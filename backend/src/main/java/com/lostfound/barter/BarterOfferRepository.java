package com.lostfound.barter;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BarterOfferRepository extends JpaRepository<BarterOffer, Long> {

    List<BarterOffer> findByListing_Owner_IdOrderByCreatedAtDesc(Long ownerId);

    List<BarterOffer> findByOfferer_IdOrderByCreatedAtDesc(Long offererId);

    List<BarterOffer> findByListing_IdAndStatus(Long listingId, BarterOfferStatus status);

    Optional<BarterOffer> findByListing_IdAndOfferer_Id(Long listingId, Long offererId);

    void deleteByListing_Id(Long listingId);

    List<BarterOffer> findByListing_IdOrderByCreatedAtDesc(Long listingId);
}
