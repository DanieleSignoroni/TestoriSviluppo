package it.testori.thip.vendite.offerteCliente;

import java.sql.*;
import it.thera.thip.vendite.offerteCliente.*;
import com.thera.thermfw.base.*;

/**
 *
 * <p></p>
 *
 * <p>
 * Company: Softre Solutions<br>
 * Author: Daniele Signoroni<br>
 * Date: 25/03/2025
 * </p>
 */

/*
 * Revisions:
 * Number   Date        Owner    Description
 * 71898    25/03/2025  DSSOF3   Prima stesura
 * 71997    11/06/2025  DSSOF3	 Aggiunta campo data pianificazione
 * 72013	24/06/2025	DSSOF3	 Aggiunta colonne
 * 72016	26/06/2025	DSSOF3	 Aggiunta colonna
 * 72280	10/01/2026	DSSOF3	 Aggiunto valore offerta in valuta aziendale
 * 72796    04/12/2026  DSSOF3	 Aggiunta colonna stato di controllo cambio articolo
 */

public class YOffertaClienteRigaPrmTM extends OffertaClienteRigaPrmTM {

	public static final String ID_DET_RIGA_OFF = "ID_DET_RIGA_OFF";

	public static final String MARKUP = "MARKUP";

	public static final String DATA_PIANIFICAZIONE = "DATA_PIAN";

	//Fix 72013
	public static final String VAL_PESATO = "VAL_PESATO";
	public static final String CON_FACTOR = "CON_FACTOR";
	//Fix 72013

	//Fix 72016
	public static final String RIFERIMENTO = "RIFERIMENTO";
	//Fix 72016
	
	public static final String PREZZO_EURO = "PREZZO_EURO";
	public static final String ALTEZZA_RICHIESTA = "ATLEZZA_RICH";
	public static final String LUNGHEZZA_RICHIESTA = "LUNGHEZZA_RICH";
	public static final String ID_AREA_APPLICATIVA = "R_AREA_APPLICATIVA";
	
	public static final String YVLR_OFF_VA = "YVLR_OFF_VA"; //72280

	// Fix 72796 inizio
	public static final String STATO_CAMBIO_ART = "STATO_CAMBIO_ART";
	// Fix 72796 fine

	public static final String TABLE_NAME_EXT = SystemParam.getSchema("THIPPERS") + "YOFF_VEN_RIG_PRM";

	private static final String CLASS_NAME = it.testori.thip.vendite.offerteCliente.YOffertaClienteRigaPrm.class.getName();

	public YOffertaClienteRigaPrmTM() throws SQLException {
		super();
	}

	protected void initialize() throws SQLException {
		super.initialize();
		setObjClassName(CLASS_NAME);
	}

	protected void initializeRelation() throws SQLException {
		super.initializeRelation();
		linkTable(TABLE_NAME_EXT);
		addAttributeOnTable("Markup", MARKUP, TABLE_NAME_EXT);
		addAttributeOnTable("DataPianificazione", DATA_PIANIFICAZIONE,TABLE_NAME_EXT);

		addAttributeOnTable("ValorePesato", VAL_PESATO, TABLE_NAME_EXT); //72013
		addAttributeOnTable("ConfidenceFactor", CON_FACTOR, TABLE_NAME_EXT); //72013

		addAttributeOnTable("Riferimento", RIFERIMENTO, TABLE_NAME_EXT); //72016
		
		addAttributeOnTable("PrezzoEuro", PREZZO_EURO, TABLE_NAME_EXT);
		addAttributeOnTable("AltezzaRichiesta", ALTEZZA_RICHIESTA, TABLE_NAME_EXT);
		addAttributeOnTable("LunghezzaRichiesta", LUNGHEZZA_RICHIESTA, TABLE_NAME_EXT);
		addAttributeOnTable("IdAreaApplicativa", ID_AREA_APPLICATIVA, TABLE_NAME_EXT);
		
		addAttributeOnTable("YValoreOffertoVA", YVLR_OFF_VA, TABLE_NAME_EXT); //72280

		// Fix 72796 inizio
		addAttributeOnTable("YStatoCambioArticolo", STATO_CAMBIO_ART, TABLE_NAME_EXT);
		// Fix 72796 fine

		getColumn(TABLE_NAME_EXT, ID_DET_RIGA_OFF).excludeFromUpdate();
		getColumn(TABLE_NAME_EXT, ID_DET_RIGA_OFF).excludeFromInsert();
	}

}

