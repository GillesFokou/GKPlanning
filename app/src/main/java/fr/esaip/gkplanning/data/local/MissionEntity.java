
package fr.esaip.gkplanning.data.local;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

@Entity(tableName = "missions")
public class MissionEntity {

    @PrimaryKey
    @NonNull
    private String id;

    private String title;
    private String description;
    private String status;

    private String assignedUserId;

    private String createdBy;
    private String createdByName;

    @ColumnInfo(defaultValue = "0")
    private int maxVolunteers;

    @ColumnInfo(defaultValue = "0")
    private long expirationAt;

    private boolean isSynced;

    private String location;

    public MissionEntity(@NonNull String id, String title, String description,
                         String status, String assignedUserId,
                         String createdBy, String createdByName,
                         int maxVolunteers, long expirationAt,
                         boolean isSynced) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.status = status;
        this.assignedUserId = assignedUserId;
        this.createdBy = createdBy;
        this.createdByName = createdByName;
        this.maxVolunteers = maxVolunteers;
        this.expirationAt = expirationAt;
        this.isSynced = isSynced;
    }

    @Ignore
    public MissionEntity(@NonNull String id, String title, String description,
                         String status, String assignedUserId, boolean isSynced) {
        this(id, title, description, status, assignedUserId,
                assignedUserId, "", 0, 0, isSynced);
    }

    @NonNull
    public String getId() {
        return id;
    }

    public void setId(@NonNull String id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    @Deprecated
    public String getAssignedUserId() {
        return assignedUserId;
    }

    @Deprecated
    public void setAssignedUserId(String assignedUserId) {
        this.assignedUserId = assignedUserId;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public String getCreatedByName() {
        return createdByName;
    }

    public void setCreatedByName(String createdByName) {
        this.createdByName = createdByName;
    }

    public int getMaxVolunteers() {
        return maxVolunteers;
    }

    public void setMaxVolunteers(int maxVolunteers) {
        this.maxVolunteers = maxVolunteers;
    }

    public long getExpirationAt() {
        return expirationAt;
    }

    public void setExpirationAt(long expirationAt) {
        this.expirationAt = expirationAt;
    }

    public boolean isSynced() {
        return isSynced;
    }

    public void setSynced(boolean synced) {
        isSynced = synced;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }
}
