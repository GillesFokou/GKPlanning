
package fr.esaip.gkplanning.data.local;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface MissionDao {

    @Query("SELECT * FROM missions")
    LiveData<List<MissionEntity>> getAllMissions();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertMission(MissionEntity mission);

    @Query("UPDATE missions SET status = :newStatus, isSynced = :isSynced WHERE id = :missionId")
    void updateMissionStatus(String missionId, String newStatus, boolean isSynced);

    @Query("SELECT COUNT(*) FROM missions WHERE status = 'COMPLETED'")
    LiveData<Integer> getCompletedCount();

    @Query("SELECT COUNT(*) FROM missions WHERE status = 'PENDING'")
    LiveData<Integer> getPendingCount();

    @Query("SELECT * FROM missions WHERE status = 'PENDING' AND expirationAt > :now")
    LiveData<List<MissionEntity>> getActiveMissions(long now);

    @Query("SELECT * FROM missions WHERE expirationAt <= :now")
    LiveData<List<MissionEntity>> getExpiredMissions(long now);

    @Query("UPDATE missions SET status = :newStatus WHERE id = :missionId")
    void updateMissionStatus(String missionId, String newStatus);

    @Query("DELETE FROM missions WHERE id = :missionId")
    void deleteMission(String missionId);
}
