package fr.esaip.gkplanning.adapter;

import android.content.Context;
import android.graphics.Bitmap;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.journeyapps.barcodescanner.BarcodeEncoder;

import java.util.ArrayList;
import java.util.List;

import fr.esaip.gkplanning.R;
import fr.esaip.gkplanning.data.local.MissionEntity;

public class MissionAdapter extends RecyclerView.Adapter<MissionAdapter.MissionViewHolder> {

    private List<MissionEntity> missionList = new ArrayList<>();

    @NonNull
    @Override
    public MissionViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_mission, parent, false);
        return new MissionViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull MissionViewHolder holder, int position) {
        MissionEntity mission = missionList.get(position);
        Context context = holder.itemView.getContext();

        holder.tvTitle.setText(mission.getTitle());
        holder.tvDescription.setText(mission.getDescription());

        String status = mission.getStatus();
        holder.tvStatus.setText(status);

        // Adaptation de la couleur du badge selon le statut avec ContextCompat
        if ("COMPLETED".equalsIgnoreCase(status)) {
            holder.tvStatus.setBackgroundColor(ContextCompat.getColor(context, R.color.colorSuccess));
        } else {
            holder.tvStatus.setBackgroundColor(ContextCompat.getColor(context, R.color.colorPending));
        }

        // Récupération dynamique de l'UID de l'utilisateur connecté
        String currentUserId = FirebaseAuth.getInstance().getCurrentUser() != null
                ? FirebaseAuth.getInstance().getCurrentUser().getUid()
                : "";

        // Affichage du bouton QR Code uniquement si la mission est liée à l'utilisateur
        if (mission.getAssignedUserId() != null && mission.getAssignedUserId().equals(currentUserId)) {
            holder.btnShareQr.setVisibility(View.VISIBLE);
            holder.btnShareQr.setOnClickListener(v -> {
                try {
                    // 1. Génération du QR Code à partir de l'ID de la mission
                    QRCodeWriter writer = new QRCodeWriter();
                    BitMatrix bitMatrix = writer.encode(
                            mission.getId(),
                            BarcodeFormat.QR_CODE,
                            500,
                            500
                    );
                    BarcodeEncoder barcodeEncoder = new BarcodeEncoder();
                    Bitmap bitmap = barcodeEncoder.createBitmap(bitMatrix);

                    // 2. Création d'une boîte de dialogue pour afficher l'image du QR Code
                    AlertDialog.Builder builder = new AlertDialog.Builder(context);
                    builder.setTitle("QR Code : " + mission.getTitle());

                    ImageView imageView = new ImageView(context);
                    imageView.setImageBitmap(bitmap);
                    imageView.setPadding(30, 30, 30, 30);
                    builder.setView(imageView);

                    builder.setPositiveButton("Fermer", (dialog, which) -> dialog.dismiss());
                    builder.show();

                } catch (Exception e) {
                    e.printStackTrace();
                    Toast.makeText(context, "Erreur lors de la génération du QR Code", Toast.LENGTH_SHORT).show();
                }
            });
        } else {
            holder.btnShareQr.setVisibility(View.GONE);
        }
    }

    @Override
    public int getItemCount() {
        return missionList.size();
    }

    // Méthode de mise à jour de la liste depuis le ViewModel
    public void setMissions(List<MissionEntity> missions) {
        this.missionList = missions;
        notifyDataSetChanged();
    }

    static class MissionViewHolder extends RecyclerView.ViewHolder {
        TextView tvTitle, tvDescription, tvStatus;
        Button btnShareQr;

        public MissionViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTitle = itemView.findViewById(R.id.tvMissionTitle);
            tvDescription = itemView.findViewById(R.id.tvMissionDescription);
            tvStatus = itemView.findViewById(R.id.tvMissionStatus);
            btnShareQr = itemView.findViewById(R.id.btnShareQr);
        }
    }
}