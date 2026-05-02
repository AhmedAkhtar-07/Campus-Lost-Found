package com.lostfound.barter;

import com.lostfound.auth.User;
import com.lostfound.lostfound.ContactPreference;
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
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "barter_listings")
public class BarterListing {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    /** Item the user has and is offering to trade. */
    @Column(nullable = false, length = 200)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ItemCategory category;

    @Column(nullable = false, length = 4000)
    private String description;

    @Column(length = 200)
    private String location;

    /** Free-text condition (e.g. "Like new", "Good", "Fair"). Optional. */
    @Column(length = 60)
    private String itemCondition;

    /** Category they want in exchange. */
    @Enumerated(EnumType.STRING)
    @Column(name = "wants_category", nullable = false, length = 30)
    private ItemCategory wantsCategory;

    /** Free-text description of what they want. */
    @Column(name = "wants_description", nullable = false, length = 1000)
    private String wantsDescription;

    @Enumerated(EnumType.STRING)
    @Column(name = "contact_preference", nullable = false, length = 10)
    private ContactPreference contactPreference;

    @Column(name = "contact_phone", length = 30)
    private String contactPhone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BarterListingStatus status = BarterListingStatus.ACTIVE;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "barter_listing_photos", joinColumns = @JoinColumn(name = "listing_id"))
    @Column(name = "filename", length = 100, nullable = false)
    private List<String> photos = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() { updatedAt = Instant.now(); }

    public Long getId() { return id; }

    public User getOwner() { return owner; }
    public void setOwner(User owner) { this.owner = owner; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public ItemCategory getCategory() { return category; }
    public void setCategory(ItemCategory category) { this.category = category; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }

    public String getItemCondition() { return itemCondition; }
    public void setItemCondition(String itemCondition) { this.itemCondition = itemCondition; }

    public ItemCategory getWantsCategory() { return wantsCategory; }
    public void setWantsCategory(ItemCategory wantsCategory) { this.wantsCategory = wantsCategory; }

    public String getWantsDescription() { return wantsDescription; }
    public void setWantsDescription(String wantsDescription) { this.wantsDescription = wantsDescription; }

    public ContactPreference getContactPreference() { return contactPreference; }
    public void setContactPreference(ContactPreference contactPreference) { this.contactPreference = contactPreference; }

    public String getContactPhone() { return contactPhone; }
    public void setContactPhone(String contactPhone) { this.contactPhone = contactPhone; }

    public BarterListingStatus getStatus() { return status; }
    public void setStatus(BarterListingStatus status) { this.status = status; }

    public List<String> getPhotos() { return photos; }
    public void setPhotos(List<String> photos) {
        this.photos = photos == null ? new ArrayList<>() : photos;
    }

    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
