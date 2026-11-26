package fr.esaip.gkplanning.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import fr.esaip.gkplanning.local.LocalCompletedStore;
import fr.esaip.gkplanning.R;

// Tâches effectuées : seulement le nom de la mission
public class CompletedMissionAdapter
        extends RecyclerView.Adapter<CompletedMissionAdapter.DoneViewHolder> {

    private List<LocalCompletedStore.Item> items = new ArrayList<>();

    public void setItems(List<LocalCompletedStore.Item> nouveaux) {
        this.items = nouveaux != null ? nouveaux : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public DoneViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_mission_done, parent, false);
        return new DoneViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull DoneViewHolder holder, int position) {
        holder.tvDoneTitle.setText(items.get(position).title);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class DoneViewHolder extends RecyclerView.ViewHolder {

        final TextView tvDoneTitle;

        DoneViewHolder(@NonNull View itemView) {
            super(itemView);
            tvDoneTitle = itemView.findViewById(R.id.tvDoneTitle);
        }
    }
}