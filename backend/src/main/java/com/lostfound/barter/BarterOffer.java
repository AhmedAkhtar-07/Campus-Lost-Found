package com.lostfound.barter;

import com.lostfound.auth.User;
import com.lostfound.lostfound.ItemCategory;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
    name = "barter_offers",
    uniqueConstraints = @UniqueConstraint(
        name = "uq_offer_per_offerer_listing",
        columnNames = {"offerer_id", "listing_id"}
    )
)
public class BarterOffer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "listing_id", nullable = false)
    private BarterListing listing;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "offerer_id", nullable = false)
    private User offerer;

    @Column(name = "offer_title", length = 200, nullable = false)
    private String offerTitle;

    @Enumerated(EnumType.STRING)
    @Column(name = "offer_category", length = 30, nullable = false)
    private ItemCategory offerCategory;

    @Lob
    @Column(name = "offer_description", nullable = false, columnDefinition = "TEXT")
    private String offerDescription;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "barter_offer_photos", joinColumns = @JoinColumn(name = "offer_id"))
    @Column(name = "filename", length = 100, nullable = false)
    private List<String> photos = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BarterOfferStatus status = BarterOfferStatus.PENDING;

    @Enumerated(EnumType.STRING)
    @Column(name = "rejection_reason", length = 30)
    private BarterRejectReason rejectionReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "responded_at")
    private Instant respondedAt;

    /** UC-14: confirm trade was completed (each side independently). */
    @Column(name = "owner_confirmed_at")
    private Instant ownerConfirmedAt;

    @Column(name = "offerer_confirmed_at")
    private Instant offererConfirmedAt;

    @PrePersist
    void onCreate() { createdAt = Instant.now(); }

    public Long getId() { return id; }

    public BarterListing getListing() { return listing; }
    public void setListing(BarterListing listing) { this.listing = listing; }

    public User getOfferer() { return offerer; }
    public void setOfferer(User offerer) { this.offerer = offerer; }

    public String getOfferTitle() { return offerTitle; }
    public void setOfferTitle(String offerTitle) { this.offerTitle = offerTitle; }

    public ItemCategory getOfferCategory() { return offerCategory; }
    public void setOfferCategory(ItemCategory offerCategory) { this.offerCategory = offerCategory; }

    public String getOfferDescription() { return offerDescription; }
    public void setOfferDescription(String offerDescription) { this.offerDescription = offerDescription; }

    public List<String> getPhotos() { return photos; }
    public void setPhotos(List<String> photos) {
        this.photos = photos == null ? new ArrayList<>() : photos;
    }

    public BarterOfferStatus getStatus() { return status; }
    public void setStatus(BarterOfferStatus status) { this.status = status; }

    public BarterRejectReason getRejectionReason() { return rejectionReason; }
    public void setRejectionReason(BarterRejectReason rejectionReason) { this.rejectionReason = rejectionReason; }

    public Instant getCreatedAt() { return createdAt; }
    public Instant getRespondedAt() { return respondedAt; }
    public void setRespondedAt(Instant respondedAt) { this.respondedAt = respondedAt; }

    public Instant getOwnerConfirmedAt() { return ownerConfirmedAt; }
    public void setOwnerConfirmedAt(Instant t) { this.ownerConfirmedAt = t; }

    public Instant getOffererConfirmedAt() { return offererConfirmedAt; }
    public void setOffererConfirmedAt(Instant t) { this.offererConfirmedAt = t; }
}
