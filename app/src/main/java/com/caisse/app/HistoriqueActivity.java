package com.caisse.app;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import java.util.List;
public class HistoriqueActivity extends AppCompatActivity {
    private ListView listeVentes;
    private TextView msgAucuneVente;
    private Button btnSupprimerTout;
    private DatabaseHelper dbHelper;
    private List<VenteHistorique> ventes;
    private HistoriqueAdapter historiqueAdapter;
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_historique);
        dbHelper=new DatabaseHelper(this);
        if (getSupportActionBar()!=null) { getSupportActionBar().setTitle("Historique des ventes"); getSupportActionBar().setDisplayHomeAsUpEnabled(true); }
        listeVentes=findViewById(R.id.listeVentes); msgAucuneVente=findViewById(R.id.msgAucuneVente); btnSupprimerTout=findViewById(R.id.btnSupprimerToutHistorique);
        btnSupprimerTout.setOnClickListener(v->confirmerSuppressionTotale());
        chargerHistorique();
    }
    private void chargerHistorique() {
        ventes=dbHelper.getToutesVentes();
        if (ventes.isEmpty()) { msgAucuneVente.setVisibility(View.VISIBLE); listeVentes.setVisibility(View.GONE); btnSupprimerTout.setEnabled(false); }
        else { msgAucuneVente.setVisibility(View.GONE); listeVentes.setVisibility(View.VISIBLE); btnSupprimerTout.setEnabled(true);
            if (historiqueAdapter==null) { historiqueAdapter=new HistoriqueAdapter(this,ventes,dbHelper); listeVentes.setAdapter(historiqueAdapter); }
            else historiqueAdapter.mettreAJourListe(ventes); }
    }
    private void confirmerSuppressionTotale() {
        new AlertDialog.Builder(this).setTitle("Supprimer tout l'historique ?").setMessage("Action irréversible.")
            .setPositiveButton("SUPPRIMER TOUT",(d,w)->{dbHelper.supprimerToutHistorique(); Toast.makeText(this,"Historique supprimé",Toast.LENGTH_SHORT).show(); chargerHistorique();})
            .setNegativeButton("ANNULER",null).show();
    }
    @Override public boolean onSupportNavigateUp() { onBackPressed(); return true; }
}
