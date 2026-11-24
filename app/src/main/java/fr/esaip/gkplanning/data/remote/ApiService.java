package fr.esaip.gkplanning.data.remote;

import fr.esaip.gkplanning.data.local.MissionEntity;
import java.util.List;
import java.util.Map;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Path;

public interface ApiService {

    @GET("missions/{userId}")
    Call<List<MissionEntity>> getMissionsForUser(@Path("userId") String userId);

    @POST("missions")
    Call<MissionEntity> createMission(@Body MissionEntity mission);

    @PUT("missions/{id}/status")
    Call<Void> updateMissionStatus(@Path("id") String missionId, @Body Map<String, String> body);
}