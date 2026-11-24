package fr.esaip.gkplanning.adapter;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import fr.esaip.gkplanning.databinding.ItemAvailabilityBinding;

public class AvailabilityAdapter extends RecyclerView.Adapter<AvailabilityAdapter.AvailabilityViewHolder> {

    public static class Item {
        public final String name;
        public final String date;

        public Item(String name, String date) {
            this.name = name;
            this.date = date;
        }
    }

    private List<Item> items = new ArrayList<>();

    public void setItems(List<Item> nouveaux) {
        this.items = nouveaux != null ? nouveaux : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public AvailabilityViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemAvailabilityBinding b = ItemAvailabilityBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new AvailabilityViewHolder(b);
    }

    @Override
    public void onBindViewHolder(@NonNull AvailabilityViewHolder holder, int position) {
        Item item = items.get(position);
        holder.b.tvAvailabilityName.setText(item.name);
        holder.b.tvAvailabilityDate.setText(item.date);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    public static class AvailabilityViewHolder extends RecyclerView.ViewHolder {
        final ItemAvailabilityBinding b;

        public AvailabilityViewHolder(ItemAvailabilityBinding b) {
            super(b.getRoot());
            this.b = b;
        }
    }
}
