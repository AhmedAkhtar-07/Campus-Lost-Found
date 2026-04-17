package com.lostfound.barter;

import com.lostfound.lostfound.ItemCategory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;

public interface BarterListingRepository
        extends JpaRepository<BarterListing, Long>, JpaSpecificationExecutor<BarterListing> {

    Page<BarterListing> findByStatusOrderByCreatedAtDesc(BarterListingStatus status, Pageable pageable);

    Page<BarterListing> findByStatusAndCategoryOrderByCreatedAtDesc(
        BarterListingStatus status, ItemCategory category, Pageable pageable
    );

    List<BarterListing> findByOwner_IdOrderByCreatedAtDesc(Long ownerId);
}
