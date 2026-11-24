package fr.esaip.gkplanning;

import android.graphics.Color;

import com.github.mikephil.charting.charts.PieChart;
import com.github.mikephil.charting.data.PieData;
import com.github.mikephil.charting.data.PieDataSet;
import com.github.mikephil.charting.data.PieEntry;
import com.github.mikephil.charting.formatter.ValueFormatter;

import java.util.ArrayList;
import java.util.List;

public class GraphiqueHelper {

    public static void afficher(PieChart graphique, int faites, int nonFaites) {

        if (faites + nonFaites == 0) {
            graphique.clear();
            graphique.setNoDataText("Aucune mission");
            graphique.invalidate();
            return;
        }

        // On n'ajoute que les parts non vides, avec leur couleur associée
        List<PieEntry> parts = new ArrayList<>();
        List<Integer> couleurs = new ArrayList<>();

        if (faites > 0) {
            parts.add(new PieEntry(faites, "Faites"));
            couleurs.add(Color.parseColor("#2E7D32"));
        }
        if (nonFaites > 0) {
            parts.add(new PieEntry(nonFaites, "Non faites"));
            couleurs.add(Color.parseColor("#F9A825"));
        }

        PieDataSet jeu = new PieDataSet(parts, "");
        jeu.setColors(couleurs);
        jeu.setSliceSpace(2f);
        jeu.setValueTextSize(12f);
        jeu.setValueTextColor(Color.WHITE);

        jeu.setValueFormatter(new ValueFormatter() {
            @Override
            public String getFormattedValue(float valeur) {
                return valeur == 0 ? "" : String.valueOf((int) valeur);
            }
        });

        graphique.setData(new PieData(jeu));
        graphique.getDescription().setEnabled(false);
        graphique.getLegend().setEnabled(false);
        graphique.setDrawEntryLabels(false);
        graphique.setDrawHoleEnabled(true);
        graphique.setHoleRadius(60f);
        graphique.setTransparentCircleAlpha(0);
        graphique.setCenterText(faites + " / " + (faites + nonFaites));
        graphique.setCenterTextSize(15f);
        graphique.setTouchEnabled(false);
        graphique.animateY(600);
        graphique.invalidate();
    }
}