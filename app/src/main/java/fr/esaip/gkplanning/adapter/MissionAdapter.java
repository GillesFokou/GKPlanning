package fr.esaip.gkplanning.adapter;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.journeyapps.barcodescanner.BarcodeEncoder;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import fr.esaip.gkplanning.R;
import fr.esaip.gkplanning.data.local.MissionEntity;

public class MissionAdapter extends RecyclerView.Adapter<MissionAdapter.MissionViewHolder> {

    public interface OnMissionActionListener {
        void onChoiceChanged(MissionEntity mission, boolean checked);
        void onScanClicked(MissionEntity mission);
        void onCancelParticipation(MissionEntity mission);
        void onDeleteMission(MissionEntity mission);
    }

    private List<MissionEntity> missionList = new ArrayList<>();
    private final boolean modeEffectuees;
    private final boolean chefMode;
    private OnMissionActionListener listener;

    private Set<String> missionsChoisies = new HashSet<>();

    // Choix faits par le bénévole, gardés tant que le serveur ne les a pas confirmés
    private final Set<String> choixLocaux = new HashSet<>();

    // Choix : vert quand coché, gris sinon
    private static final ColorStateList CHOIX_VERT = new ColorStateList(
            new int[][]{
                    new int[]{android.R.attr.state_checked},
                    new int[]{}
            },
            new int[]{
                    Color.parseColor("#2E7D32"),
                    Color.parseColor("#9E9E9E")
            });

    public MissionAdapter(boolean modeEffectuees) {
        this(modeEffectuees, false);
    }

    public MissionAdapter(boolean modeEffectuees, boolean chefMode) {
        this.modeEffectuees = modeEffectuees;
        this.chefMode = chefMode;
    }

    public void setOnMissionActionListener(OnMissionActionListener listener) {
        this.listener = listener;
    }

    // Mettre à jour les participations depuis Firestore
    public void setParticipations(Set<String> participations) {

        Set<String> serveur = participations != null
                ? new HashSet<>(participations)
                : new HashSet<>();

        // Ce que le serveur confirme n'a plus besoin d'être gardé en attente
        choixLocaux.removeAll(serveur);

        // Garder le choix coché tant que le serveur n'a pas répondu
        this.missionsChoisies = new HashSet<>(serveur);
        this.missionsChoisies.addAll(choixLocaux);

        notifyDataSetChanged();
    }

    // La mission est-elle choisie par le bénévole ?
    public boolean isChoisie(String missionId) {
        return missionId != null && missionsChoisies.contains(missionId);
    }

    // Modifier localement l'état d'une participation
    public void setParticipationState(String missionId, boolean participe) {

        if (participe) {
            missionsChoisies.add(missionId);
        } else {
            missionsChoisies.remove(missionId);
            choixLocaux.remove(missionId);
        }

        for (int i = 0; i < missionList.size(); i++) {
            String id = missionList.get(i).getId();
            if (id != null && id.equals(missionId)) {
                notifyItemChanged(i);
                break;
            }
        }
    }

    @NonNull
    @Override
    public MissionViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.activity_mission, parent, false);
        return new MissionViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull MissionViewHolder holder, int position) {

        MissionEntity mission = missionList.get(position);
        Context context = holder.itemView.getContext();

        holder.tvNumber.setText(String.valueOf(position + 1));
        holder.tvTitle.setText(mission.getTitle());
        holder.tvDescription.setText(mission.getDescription());

        String status = mission.getStatus();
        holder.tvStatus.setText(status);

        if ("COMPLETED".equalsIgnoreCase(status)) {
            holder.tvStatus.setBackgroundColor(
                    ContextCompat.getColor(context, R.color.colorSuccess));
        } else {
            holder.tvStatus.setBackgroundColor(
                    ContextCompat.getColor(context, R.color.colorPending));
        }

        // Lieu : toujours visible
        holder.btnMap.setVisibility(View.VISIBLE);
        holder.btnMap.setOnClickListener(v -> {
            String lieu = mission.getLocation();

            if (lieu == null || lieu.isEmpty()) {
                Toast.makeText(context, "Aucun lieu renseigné",
                        Toast.LENGTH_SHORT).show();
                return;
            }

            Uri uri = Uri.parse("geo:0,0?q=" + Uri.encode(lieu));
            context.startActivity(new Intent(Intent.ACTION_VIEW, uri));
        });

        // Choix
        holder.cbChoix.setOnCheckedChangeListener(null);
        holder.cbChoix.setButtonTintList(CHOIX_VERT);
        holder.cbChoix.setTextColor(CHOIX_VERT);

        if (chefMode) {
            holder.cbChoix.setVisibility(View.GONE);
        } else if (modeEffectuees) {
            // Mission effectuée : choix visible, coché et non modifiable
            holder.cbChoix.setVisibility(View.VISIBLE);
            holder.cbChoix.setChecked(true);
            holder.cbChoix.setEnabled(false);
        } else {
            holder.cbChoix.setVisibility(View.VISIBLE);
            holder.cbChoix.setEnabled(true);

            // Cocher automatiquement si le bénévole participe
            holder.cbChoix.setChecked(
                    missionsChoisies.contains(mission.getId()));

            holder.cbChoix.setOnCheckedChangeListener((btn, checked) -> {

                // Garder le choix coché (ou le retirer) tout de suite,
                // même si la liste est redessinée avant la réponse du serveur
                if (checked) {
                    missionsChoisies.add(mission.getId());
                    choixLocaux.add(mission.getId());
                } else {
                    missionsChoisies.remove(mission.getId());
                    choixLocaux.remove(mission.getId());
                }

                if (listener != null) {
                    listener.onChoiceChanged(mission, checked);
                }
            });
        }

        // Scan
        if (chefMode) {
            holder.btnScan.setVisibility(View.GONE);
            holder.btnScan.setOnClickListener(null);
        } else if (modeEffectuees) {
            // Mission effectuée : bouton visible mais désactivé
            holder.btnScan.setVisibility(View.VISIBLE);
            holder.btnScan.setEnabled(false);
            holder.btnScan.setText("Scanné");
            holder.btnScan.setOnClickListener(null);
        } else {
            holder.btnScan.setVisibility(View.VISIBLE);
            holder.btnScan.setEnabled(true);
            holder.btnScan.setText("Scan");
            holder.btnScan.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onScanClicked(mission);
                }
            });
        }

        // Annuler la participation (uniquement pour les missions à venir)
        if (!chefMode && !modeEffectuees) {
            holder.btnCancelParticipation.setVisibility(View.VISIBLE);
            holder.btnCancelParticipation.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onCancelParticipation(mission);
                }
            });
        } else {
            holder.btnCancelParticipation.setVisibility(View.GONE);
            holder.btnCancelParticipation.setOnClickListener(null);
        }

        if (chefMode) {
            holder.btnShareQr.setVisibility(View.VISIBLE);
            holder.btnShareQr.setOnClickListener(v -> {
                try {
                    QRCodeWriter writer = new QRCodeWriter();
                    BitMatrix bitMatrix = writer.encode(
                            mission.getId(), BarcodeFormat.QR_CODE, 500, 500);

                    BarcodeEncoder barcodeEncoder = new BarcodeEncoder();
                    Bitmap bitmap = barcodeEncoder.createBitmap(bitMatrix);

                    AlertDialog.Builder builder = new AlertDialog.Builder(context);
                    builder.setTitle("QR Code : " + mission.getTitle());

                    ImageView imageView = new ImageView(context);
                    imageView.setImageBitmap(bitmap);
                    imageView.setPadding(30, 30, 30, 30);

                    builder.setView(imageView);
                    builder.setPositiveButton("Fermer",
                            (dialog, which) -> dialog.dismiss());
                    builder.show();

                } catch (Exception e) {
                    e.printStackTrace();
                    Toast.makeText(context,
                            "Erreur lors de la génération du QR Code",
                            Toast.LENGTH_SHORT).show();
                }
            });
        } else {
            holder.btnShareQr.setVisibility(View.GONE);
            holder.btnShareQr.setOnClickListener(null);
        }

        if (chefMode) {
            holder.btnDeleteMission.setVisibility(View.VISIBLE);
            holder.btnDeleteMission.setOnClickListener(v -> {
                new AlertDialog.Builder(context)
                        .setTitle("Supprimer la mission")
                        .setMessage("Voulez-vous vraiment supprimer cette mission ?")
                        .setPositiveButton("Supprimer", (dialog, which) -> {
                            if (listener != null) {
                                listener.onDeleteMission(mission);
                            }
                        })
                        .setNegativeButton("Annuler", null)
                        .show();
            });
        } else {
            holder.btnDeleteMission.setVisibility(View.GONE);
            holder.btnDeleteMission.setOnClickListener(null);
        }
    }

    @Override
    public int getItemCount() {
        return missionList.size();
    }

    public void setMissions(List<MissionEntity> missions) {
        this.missionList = missions != null ? missions : new ArrayList<>();
        notifyDataSetChanged();
    }

    static class MissionViewHolder extends RecyclerView.ViewHolder {

        TextView tvNumber, tvTitle, tvDescription, tvStatus;
        ImageButton btnMap;
        CheckBox cbChoix;
        Button btnScan, btnShareQr, btnCancelParticipation, btnDeleteMission;

        public MissionViewHolder(@NonNull View itemView) {
            super(itemView);

            tvNumber = itemView.findViewById(R.id.tvMissionNumber);
            tvTitle = itemView.findViewById(R.id.tvMissionTitle);
            tvDescription = itemView.findViewById(R.id.tvMissionDescription);
            tvStatus = itemView.findViewById(R.id.tvMissionStatus);

            btnMap = itemView.findViewById(R.id.btnMap);
            cbChoix = itemView.findViewById(R.id.cbChoix);
            btnScan = itemView.findViewById(R.id.btnScan);
            btnShareQr = itemView.findViewById(R.id.btnShareQr);

            btnCancelParticipation =
                    itemView.findViewById(R.id.btnCancelParticipation);

            btnDeleteMission =
                    itemView.findViewById(R.id.btnDeleteMission);
        }
    }
}