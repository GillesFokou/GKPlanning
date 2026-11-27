package fr.esaip.gkplanning.adapter;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import fr.esaip.gkplanning.data.local.MissionEntity;
import fr.esaip.gkplanning.databinding.ActivityMissionTableBinding;

public class MissionTableAdapter extends RecyclerView.Adapter<MissionTableAdapter.MissionViewHolder> {

    public interface OnQrClickListener {
        void onQrClick(MissionEntity mission);
    }

    public interface OnDeleteClickListener {
        void onDeleteClick(MissionEntity mission);
    }

    private List<MissionEntity> missions = new ArrayList<>();
    private final OnQrClickListener qrListener;
    private OnDeleteClickListener deleteListener;

    public MissionTableAdapter(OnQrClickListener qrListener) {
        this.qrListener = qrListener;
    }

    public void setOnDeleteClickListener(OnDeleteClickListener deleteListener) {
        this.deleteListener = deleteListener;
    }

    public void setMissions(List<MissionEntity> nouvelles) {
        this.missions = nouvelles != null ? nouvelles : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public MissionViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ActivityMissionTableBinding b = ActivityMissionTableBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new MissionViewHolder(b);
    }

    @Override
    public void onBindViewHolder(@NonNull MissionViewHolder holder, int position) {
        final MissionEntity m = missions.get(position);
        ActivityMissionTableBinding b = holder.b;

        b.tvMissionNumber.setText(String.valueOf(position + 1));
        b.tvMissionTitle.setText(m.getTitle());
        b.tvMissionDescription.setText(m.getDescription());

        long fin = m.getExpirationAt();
        if (fin > 0) {
            b.tvMissionEnd.setText("Fin : " + new SimpleDateFormat(
                    "dd/MM/yyyy 'à' HH:mm", Locale.FRANCE).format(new Date(fin)));
            b.tvMissionEnd.setVisibility(View.VISIBLE);
        } else {
            b.tvMissionEnd.setVisibility(View.GONE);
        }

        final String lieu = m.getLocation();
        if (lieu == null || lieu.trim().isEmpty()) {
            b.tvMissionLink.setText("—");
            b.tvMissionLink.setOnClickListener(null);
            b.tvMissionLink.setClickable(false);
        } else {
            b.tvMissionLink.setText("Voir");
            b.tvMissionLink.setClickable(true);
            b.tvMissionLink.setOnClickListener(v -> ouvrirCarte(v.getContext(), lieu.trim()));
        }

        b.btnShareQr.setOnClickListener(v -> {
            if (qrListener != null) {
                qrListener.onQrClick(m);
            }
        });

        b.btnDeleteMission.setOnClickListener(v -> {
            if (deleteListener != null) {
                deleteListener.onDeleteClick(m);
            }
        });

        boolean faite = "COMPLETED".equalsIgnoreCase(m.getStatus());
        b.tvMissionStatus.setText(faite ? "Fait" : "À faire");
        b.tvMissionStatus.setTextColor(Color.parseColor(faite ? "#2E7D32" : "#F9A825"));
    }

    @Override
    public int getItemCount() {
        return missions.size();
    }

    private void ouvrirCarte(Context context, String lieu) {
        Uri uri;
        if (lieu.startsWith("http")) {
            uri = Uri.parse(lieu);
        } else {
            uri = Uri.parse("geo:0,0?q=" + Uri.encode(lieu));
        }
        try {
            context.startActivity(new Intent(Intent.ACTION_VIEW, uri));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(context, "Aucune application pour ouvrir ce lien", Toast.LENGTH_SHORT).show();
        }
    }

    public static class MissionViewHolder extends RecyclerView.ViewHolder {
        final ActivityMissionTableBinding b;

        public MissionViewHolder(ActivityMissionTableBinding b) {
            super(b.getRoot());
            this.b = b;
        }
    }
}