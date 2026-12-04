package it.testori.thip.vendite.offerteCliente;

import com.thera.thermfw.base.Trace;
import com.thera.thermfw.common.BaseComponentsCollection;
import com.thera.thermfw.common.ErrorMessage;
import com.thera.thermfw.persist.*;
import com.thera.thermfw.type.DecimalType;

import java.math.*;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Vector;

import it.thera.thip.vendite.generaleVE.PersDatiVen;
import it.thera.thip.vendite.offerteCliente.*;
import it.thera.thip.vendite.offerteCliente.web.DatiArticoloRigaOfferta;
import it.testori.thip.base.articolo.YArticoloCosto;
import it.testori.thip.base.cliente.YClienteVendita;
import it.testori.thip.logis.bas.YCostantiTestori;
import it.testori.thip.magazzino.generalemag.CreaLottiTestoriUtils;
import it.testori.thip.vendite.generaleVE.GestioneCalcoloCosti;
import it.thera.thip.base.articolo.ArticoloCliente;
import it.thera.thip.base.articolo.ArticoloCosto;
import it.thera.thip.base.articolo.ArticoloIntestatario;
import it.thera.thip.base.articolo.ClasseD;
import it.thera.thip.base.azienda.Azienda;
import it.thera.thip.base.comuniVenAcq.ContenitoreRiga;
import it.thera.thip.base.generale.UnitaMisura;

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
 * 72013	24/06/2025	DSSOF3	 Aggiunta campi
 * 72016	26/06/2025	DSSOF3	 Aggiunta campo
 * 72095	26/08/2025	DSSOF3	 Calcolo valore pesato post calcolo importi riga.
 * 72104	02/09/2025	DSSOF3	 Gestione cambio articolo in riga esistente
 * 72280	10/01/2026	DSSOF3	 Aggiunto valore offerta in valuta aziendale
 * 72562	03/07/2026	DSSOF3	 Gestione aggiornamento articolo/articolo cliente se cliente gestisce bonifico pezza e articolo e' una pezza.
 * 72796    04/12/2026   DSSOF3	 Stato di controllo cambio articolo
 */

public class YOffertaClienteRigaPrm extends OffertaClienteRigaPrm {

	private static final String STMT_UPDATE_VLR_OFF_VA = "UPDATE "+YOffertaClienteRigaPrmTM.TABLE_NAME_EXT+"  "
			+ "SET "+YOffertaClienteRigaPrmTM.YVLR_OFF_VA+" = ? "
			+ "WHERE "+YOffertaClienteRigaPrmTM.ID_AZIENDA+" = ? "
			+ "AND "+YOffertaClienteRigaPrmTM.ID_ANNO_OFF+" = ? "
			+ "AND "+YOffertaClienteRigaPrmTM.ID_NUMERO_OFF+" = ? "
			+ "AND "+YOffertaClienteRigaPrmTM.ID_RIGA_OFF+" = ?";
	public static CachedStatement cUpdateValoreOffertoVA = new CachedStatement(STMT_UPDATE_VLR_OFF_VA);

	//72796 <
	public static final char CAMBIO_ARTICOLO_NON_SIGNIFICATIVO = '0';
	public static final char CAMBIO_ARTICOLO_DA_CONTROLLARE = '1';
	public static final char CAMBIO_ARTICOLO_CONTROLLATO = '2';
	protected char iYStatoCambioArticolo = CAMBIO_ARTICOLO_NON_SIGNIFICATIVO;
	//72796 >

	protected BigDecimal iMarkup;

	/**
	 * Attributo di servizio, e' la copia del {@link #getCostoUnitario()}.<br>
	 */
	protected BigDecimal iYCostoUnitario;

	protected Date iDataPianificazione;

	//Fix 72013
	protected BigDecimal iValoreNominale = null;
	protected BigDecimal iConfidenceFactor = null;
	protected BigDecimal iValorePesato = null;
	//Fix 72013

	protected String iRiferimento; //Fix 72016

	protected boolean iCambioArticoloGUI = false; //72104

	protected BigDecimal iPrezzoEuro;

	protected String iAltezzaRichiesta;
	protected String iLunghezzaRichiesta;

	protected Proxy iAreaApplicativa = new Proxy(it.thera.thip.base.articolo.ClasseD.class);

	protected BigDecimal iYValoreOffertoVA; //72280

	public YOffertaClienteRigaPrm() {
		setIdAzienda(Azienda.getAziendaCorrente());
	}

	@Override
	public void setIdAzienda(String idAzienda) {
		super.setIdAzienda(idAzienda);
		if(iAreaApplicativa != null) {
			String key = iAreaApplicativa.getKey();
			iAreaApplicativa.setKey(KeyHelper.replaceTokenObjectKey(key, 1, idAzienda));
		}
	}

	public void setMarkup(BigDecimal markup) {
		this.iMarkup = markup;
		setDirty();
	}

	public BigDecimal getMarkup() {
		return iMarkup;
	}

	public BigDecimal getYCostoUnitario() {
		return iYCostoUnitario;
	}

	public void setYCostoUnitario(BigDecimal iYCostoUnitario) {
		this.iYCostoUnitario = iYCostoUnitario;
		setDirty();
	}

	public Date getDataPianificazione() {
		return iDataPianificazione;
	}

	public void setDataPianificazione(Date iDataPianificazione) {
		this.iDataPianificazione = iDataPianificazione;
		setDirty();
	}

	//Fix 72013
	public BigDecimal getValoreNominale() {
		return getValoreOfferto();
	}

	public void setValoreNominale(BigDecimal valoreNominale) {
		this.iValoreNominale = valoreNominale;
	}

	public BigDecimal getConfidenceFactor() {
		return iConfidenceFactor;
	}

	public void setConfidenceFactor(BigDecimal confidenceFactor) {
		this.iConfidenceFactor = confidenceFactor;
		setDirty();
	}

	public BigDecimal getValorePesato() {
		return iValorePesato;
	}

	public void setValorePesato(BigDecimal valorePesato) {
		this.iValorePesato = valorePesato;
		setDirty();
	}
	//Fix 72013

	//Fix 72016
	public String getRiferimento() {
		return iRiferimento;
	}

	public void setRiferimento(String iRiferimento) {
		this.iRiferimento = iRiferimento;
		setDirty();
	}
	//Fix 72016

	//Fix 72104
	public boolean isCambioArticoloGUI() {
		return iCambioArticoloGUI;
	}

	public void setCambioArticoloGUI(boolean iCambioArticoloGUI) {
		this.iCambioArticoloGUI = iCambioArticoloGUI;
	}

	//72796 <
	public char getYStatoCambioArticolo() {
		return iYStatoCambioArticolo;
	}

	public void setYStatoCambioArticolo(char statoCambioArticolo) {
		iYStatoCambioArticolo = statoCambioArticolo;
		setDirty();
	}
	//72796 >

	public BigDecimal getPrezzoEuro() {
		return iPrezzoEuro;
	}

	public void setPrezzoEuro(BigDecimal iPrezzoEuro) {
		this.iPrezzoEuro = iPrezzoEuro;
		setDirty();
	}

	public String getAltezzaRichiesta() {
		return iAltezzaRichiesta;
	}

	public void setAltezzaRichiesta(String iAltezzaRichiesta) {
		this.iAltezzaRichiesta = iAltezzaRichiesta;
		setDirty();
	}

	public String getLunghezzaRichiesta() {
		return iLunghezzaRichiesta;
	}

	public void setLunghezzaRichiesta(String iLunghezzaRichiesta) {
		this.iLunghezzaRichiesta = iLunghezzaRichiesta;
		setDirty();
	}

	public void setAreaApplicativa(ClasseD classeD) {
		this.iAreaApplicativa.setObject(classeD);
		setDirty();
	}

	public ClasseD getAreaApplicativa() {
		return (ClasseD)iAreaApplicativa.getObject();
	}

	public void setAreaApplicativaKey(String key) {
		iAreaApplicativa.setKey(key);
		setDirty();
	}

	public String getAreaApplicativaKey() {
		return iAreaApplicativa.getKey();
	}

	public void setIdAreaApplicativa(String idAreaApplicativa) {
		iAreaApplicativa.setKey(KeyHelper.replaceTokenObjectKey(iAreaApplicativa.getKey(),2,idAreaApplicativa));
		setDirty();
	}

	public String getIdAreaApplicativa() {
		return KeyHelper.getTokenObjectKey(iAreaApplicativa.getKey(),2);
	}

	//72280
	public BigDecimal getYValoreOffertoVA() {
		return iYValoreOffertoVA;
	}

	public void setYValoreOffertoVA(BigDecimal iYValoreOffertoVA) {
		this.iYValoreOffertoVA = iYValoreOffertoVA;
		setDirty();
	}
	//72280

	@Override
	public ErrorMessage checkIdArticolo() {
		ErrorMessage em = super.checkIdArticolo();
		if(em != null && em.getId().equals("THIP40T930") && isCambioArticoloGUI())
			em = null;
		return em;
	}
	//Fix 72104

	@SuppressWarnings({ "rawtypes" })
	@Override
	public Vector checkAll(BaseComponentsCollection components) {
		Vector errors = new Vector();
		errors = super.checkAll(components);
		/*ErrorMessage emArtCos = controllaArticoloCosto();
		if(emArtCos != null)
			errors.add(emArtCos);
		 */
		return errors;
	}

	public ErrorMessage controllaArticoloCosto() {
		Integer idVersione = (getArticoloVersRichiesta() == null) ? ContenitoreRiga.VERSIONE_DUMMY : getArticoloVersRichiesta().getIdVersione();
		Integer idConfigurazione = (getConfigurazione() == null) ? null : getConfigurazione().getIdConfigurazione();
		ArticoloCosto articoloCosto =
				ArticoloCosto.elementWithKey(
						Azienda.getAziendaCorrente(),
						getIdArticolo(),
						idVersione,
						idConfigurazione,
						PersDatiVen.getCurrentPersDatiVen().getTipoCosto() != null ? PersDatiVen.getCurrentPersDatiVen().getTipoCosto().getIdTipoCosto() : ""
						);
		if (articoloCosto != null 
				&& articoloCosto instanceof YArticoloCosto
				&& ((YArticoloCosto)articoloCosto).getRilevatoErrore()
				&& ((YArticoloCosto)articoloCosto).getMessaggioErrore() != null) {
			return new ErrorMessage(GestioneCalcoloCosti.YT_0000003,new String[] {((YArticoloCosto)articoloCosto).getMessaggioErrore()});
		}
		return null;
	}

	@Override
	public int save() throws SQLException {
		if(getYCostoUnitario() != null) {
			setCostoUnitario(getYCostoUnitario());
		}
		if(isCambioArticoloGUI()) {
			setCostoUnitario(recuperaCostoUnitario());
			setIdAreaApplicativa(getArticolo().getIdClasseD());
		}
		if(!isOnDB() && getIdAreaApplicativa() == null) {
			setIdAreaApplicativa(getArticolo().getIdClasseD());
		}
		//72796 <
		if (isCambioArticoloGUI()) {
			setYStatoCambioArticolo(CAMBIO_ARTICOLO_DA_CONTROLLARE);
		}
		//72796 >
		int rc = super.save();
		if(rc > 0 && isOnDB()) {
			//72280
			BigDecimal valoreOffertoVA = getValoreOffertoVA();
			if(valoreOffertoVA != null) {
				aggiornaValoreOffertoVA(valoreOffertoVA);
			}
			//72280
		}
		return rc;
	}

	//72280
	public int aggiornaValoreOffertoVA(BigDecimal val) throws SQLException {
		PreparedStatement ps = cUpdateValoreOffertoVA.getStatement();
		Database db = ConnectionManager.getCurrentDatabase();
		ps.setBigDecimal(1, val);
		db.setString(ps, 2, getIdAzienda());
		db.setString(ps, 3, getAnnoDocumento());
		db.setString(ps, 4, getNumeroDocumento());
		db.setString(ps, 5, getNumeroRigaDocumento().toString());
		if (ps.executeUpdate() >= 0)
			return 1;
		return -100;
	}
	//72280

	//72095 Inizio

	protected BigDecimal recuperaCostoUnitario() {
		DatiArticoloRigaOfferta da = (DatiArticoloRigaOfferta) Factory.createObject(DatiArticoloRigaOfferta.class);
		da.setArticolo(getArticolo());
		da.setConfigurazione(getConfigurazione());
		da.setVersioneCorrente(getArticoloVersRichiesta());
		try {
			da.impostaCostoUnitario();
		} catch (Exception e) {
			e.printStackTrace(Trace.excStream);
		}
		DecimalType dt = new DecimalType();
		dt.setCorrespondingJavaClass(BigDecimal.class);
		return (BigDecimal) dt.stringToObject(da.getCostoUnitario());
	}

	@Override
	protected void calcolaImportiRiga() {
		super.calcolaImportiRiga();
		setValoreNominale(getValoreOfferto());
		calcolaValorePesato();
	}

	protected void calcolaValorePesato() {
		BigDecimal confidenceFactor = getConfidenceFactor();
		BigDecimal valoreNominale = getValoreNominale();

		if (valoreNominale == null || confidenceFactor == null) {
			setValorePesato(null);
			return;
		}

		BigDecimal cento = new BigDecimal(100);
		BigDecimal calcolato = valoreNominale.multiply(confidenceFactor).divide(cento, 6, RoundingMode.HALF_UP);

		setValorePesato(calcolato);
	}

	//72095 Fine

	@Override
	public boolean initializeOwnedObjects(boolean result) {
		boolean ret = super.initializeOwnedObjects(result);
		setYCostoUnitario(getCostoUnitario());
		return ret;
	}

	public void setEqual(Copyable obj) throws CopyException {
		super.setEqual(obj);
		YOffertaClienteRigaPrm yoffertaClienteRigaPrm = (YOffertaClienteRigaPrm) obj;
		iAreaApplicativa.setEqual(yoffertaClienteRigaPrm.iAreaApplicativa);
	}

	@Override
	public ArticoloIntestatario recuperaArticoloIntestatario(boolean creaOggetto) {
		ArticoloIntestatario artInt = super.recuperaArticoloIntestatario(creaOggetto);
		//72562 <
		OffertaCliente testata = (OffertaCliente) getTestata();
		if(creaOggetto 
				&& (artInt != null && !artInt.isOnDB())
				&& (testata.getCliente() instanceof YClienteVendita && ((YClienteVendita)testata.getCliente()).isBonificoPezza())
				&& CreaLottiTestoriUtils.isArticoloGestionePezze(getArticolo(), CreaLottiTestoriUtils.PRODUZIONE)) {
			try {
				int rc = YCostantiTestori.gestioneAggiornamentoUnitaMisuraNetta(this, (ArticoloCliente) artInt);
				//..La prima volta aggiorno l'unita' di misura di 
				UnitaMisura unNetta = YCostantiTestori.getUnitaMisuraGestionePezze();
				if(unNetta != null && !getIdUMRif().equals(unNetta.getIdUnitaMisura())) {
					setIdUMRif(unNetta.getIdUnitaMisura());
				}
				Trace.excStream.println(" -> Softre : rc aggiornamento articolo/articolo cliente : "+rc);
			}catch (Exception e) {
				Trace.excStream.println(" -> Softre : exc aggiornamento articolo/articolo cliente : "+e.getMessage());
				e.printStackTrace(Trace.excStream);
			}
		}
		//72562 >
		return artInt;
	}
}

