package it.softre.thip.acquisti.documentoAC;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import com.thera.thermfw.base.Trace;
import com.thera.thermfw.common.ErrorMessage; // Fix 72XXX
import com.thera.thermfw.persist.*;

import it.testori.thip.base.articolo.YArticolo;
import it.testori.thip.base.articolo.YArticoloDatiMagaz;
import it.testori.thip.magazzino.generalemag.CreaLottiTestoriUtils;
import it.thera.thip.acquisti.documentoAC.*;
import it.thera.thip.base.articolo.ArticoloDatiMagaz;
import it.thera.thip.base.azienda.Azienda;
import it.thera.thip.base.comuniVenAcq.AzioneMagazzino; // Fix 72XXX
import it.thera.thip.base.comuniVenAcq.DocumentoOrdineRiga;
import it.thera.thip.base.comuniVenAcq.DocumentoOrdineRigaLotto;
import it.thera.thip.base.comuniVenAcq.DocumentoRigaLotto;
import it.thera.thip.base.comuniVenAcq.QuantitaInUMRif;
import it.thera.thip.base.documenti.StatoAvanzamento;
import it.thera.thip.cs.ThipException;
import it.thera.thip.datiTecnici.distinta.EsplosioneNodo;
import it.thera.thip.datiTecnici.modpro.EspNodoArticoloBase;
import it.thera.thip.magazzino.generalemag.Lotto;
import it.thera.thip.magazzino.generalemag.PersDatiMagazzino;
import it.thera.thip.magazzino.movimenti.MovimentoMagazzino;
import it.thera.thip.magazzino.saldi.SaldoMagLotto;
import it.thera.thip.produzione.ordese.AttivitaEsecMateriale;
import it.testori.thip.vendite.generaleVE.web.SelezioneMultiplaLottoTestori;

/**
 * <p></p>
 *
 * <p>
 * Company: Softre Solutions<br>
 * Author: Daniele Signoroni<br>
 * Date: 14/07/2022
 * </p>
 */

/*
 * Revisions:
 * Number   Date        Owner    Description
 * 70637	14/07/2026	DSSOF3	 Aggiunto flag ventilata
 * 71992    04/06/2025  DSSOF3   Prima stesura
 * 72014	26/06/2025	DSSOF3	 Gestione lotti pezze c/lav
 * 72018	27/06/2025	DSSOF3	 Rimozione settaggio riga provvisoria
 * 72320	28/01/2026	DSSOF3	 Generazione riga secondaria da modello, se su articolo ce' flag 'Floor stock C/Lav' allora non genero la riga, conto lavoro pezze, gestione lotti in caso di lotto subbio inesistente.
 * 72492	19/05/2026	DSSOF3	 Selezione multipla lotto.
 * 72572	09/07/2026	DSSOF3	 Nuovo metodo per reperimento lotto dummy.
 * 72XXX 	04/12/2026  DSSOF3	 Quadratura lotti nei rientri da conto lavoro.
 */

public class YDocumentoAcqRigaPrm extends DocumentoAcqRigaPrm {

	protected boolean iVentilata = false;

	protected boolean iGeneraLottiTsAuto; //72014

	protected String iChiaviLottiMultSel; //72492

	public boolean isGeneraLottiTsAuto() {
		return iGeneraLottiTsAuto;
	}

	public void setGeneraLottiTsAuto(boolean iGeneraLottiTsAuto) {
		this.iGeneraLottiTsAuto = iGeneraLottiTsAuto;
	}

	public YDocumentoAcqRigaPrm() {
		setVentilata(false);
		setGeneraLottiTsAuto(false);
	}

	public void setVentilata(boolean ventilata) {
		this.iVentilata = ventilata;
		setDirty();
	}

	public boolean getVentilata() {
		return iVentilata;
	}

	//72492 <
	public String getChiaviLottiMultSel() {
		return iChiaviLottiMultSel;
	}

	public void setChiaviLottiMultSel(String iChiaviLottiMultipliSelezionati) {
		this.iChiaviLottiMultSel = iChiaviLottiMultipliSelezionati;
	}
	//72492 >

	@Override
	public int save() throws SQLException {
		if(isOnDB())
			setVentilata(false);
		if(isOnDB() && isGeneraLottiTsAuto()) {
			creaLottiAutomaticiTestori();
		}
		//72492 <
		if(getChiaviLottiMultSel() != null)
			popolaLottiSelezioneMultipla();
		//72492 >
		int rc = super.save();
		return rc;
	}

	//72492 <
	@SuppressWarnings({ "unchecked", "rawtypes" })
	protected void popolaLottiSelezioneMultipla() throws ThipException {
		boolean adattaQta = SelezioneMultiplaLottoTestori.isCausaliTestataAdattaQuantitaLottiRiga(getTestata().getIdCau());
		List<DocumentoAcqRigaLottoPrm> nuoviLotti = costruisciDocumentoAcquistoRigaLottoPrmListSelezioneMultipla();
		DocumentoAcqRigaLottoPrm lottoDummy = (DocumentoAcqRigaLottoPrm) dammiLottoDummy(getRigheLotto());
		if (nuoviLotti.isEmpty()) {
			return;
		}
		if(adattaQta) {
			if(nuoviLotti.size() > 0) {
				getRigheLotto().remove(lottoDummy);
				Map totQtaLottiEsistenti = caricaLeQuantitaLotto(getRigheLotto());
				Map totQtaLottiNuovi = caricaLeQuantitaLotto(nuoviLotti);
				QuantitaInUMRif totQtaNuoviLotti = sommaQuantita((List) totQtaLottiNuovi.get(String.valueOf(getStatoAvanzamento())));
				QuantitaInUMRif totQtaEsistentiLotti = sommaQuantita((List) totQtaLottiEsistenti.get(String.valueOf(getStatoAvanzamento())));
				BigDecimal qtaInUMPrm = ((BigDecimal) totQtaNuoviLotti.getQuantitaInUMPrm().add(totQtaEsistentiLotti.getQuantitaInUMPrm()));
				if(getStatoAvanzamento() == StatoAvanzamento.PROVVISORIO) {
					setQtaInUMAcq(qtaInUMPrm);
					setQtaInUMPrm(qtaInUMPrm);
					getQtaPropostaEvasione().setQuantitaInUMPrm(qtaInUMPrm);
					getQtaPropostaEvasione().setQuantitaInUMRif(qtaInUMPrm);
				}else if(getStatoAvanzamento() == StatoAvanzamento.DEFINITIVO) {
					setQtaInUMAcq(qtaInUMPrm);
					setQtaInUMPrm(qtaInUMPrm);
					getQtaAttesaEvasione().setQuantitaInUMPrm(qtaInUMPrm);
					getQtaAttesaEvasione().setQuantitaInUMRif(qtaInUMPrm);
				}
				getRigheLotto().addAll(nuoviLotti);
			}
		}else {
			List<DocumentoAcqRigaLottoPrm> righe = getRigheLotto();
			BigDecimal qtaRichiesta = getServizioQta().getQuantitaInUMPrm();

			DocumentoAcqRigaLottoPrm primoNuovo = nuoviLotti.get(0);
			BigDecimal quantitaPrimoLotto = null;
			if(getStatoAvanzamento() == StatoAvanzamento.DEFINITIVO)
				quantitaPrimoLotto = primoNuovo.getQtaAttesaEvasione().getQuantitaInUMRif();
			else
				quantitaPrimoLotto = primoNuovo.getQtaPropostaEvasione().getQuantitaInUMRif();
			if (quantitaPrimoLotto.compareTo(qtaRichiesta) >= 0) {
				int n = nuoviLotti.size();
				BigDecimal qtaPrimo = qtaRichiesta.subtract(BigDecimal.valueOf(n - 1));

				primoNuovo.setQtaInUMPrm(qtaPrimo);
				primoNuovo.setQtaInUMAcq(qtaPrimo);

				for (int i = 1; i < n; i++) {
					DocumentoAcqRigaLottoPrm lotto = nuoviLotti.get(i);

					lotto.setQtaInUMPrm(BigDecimal.ONE);
					lotto.setQtaInUMAcq(BigDecimal.ONE);
				}

				if (lottoDummy != null) {
					righe.remove(lottoDummy);
				}

				righe.addAll(nuoviLotti);
				return;
			}

			for (DocumentoAcqRigaLottoPrm nuovo : nuoviLotti) {

				righe.add(nuovo);

				QuantitaInUMRif sumQta = sommaQuantita((ArrayList)caricaLeQuantitaLotto(righe).get(String.valueOf(getStatoAvanzamento())));
				BigDecimal totale = sumQta.getQuantitaInUMPrm();
				if (totale.compareTo(qtaRichiesta) <= 0) {
					continue;
				}

				BigDecimal eccedenza = totale.subtract(qtaRichiesta);
				if (lottoDummy != null) {
					eccedenza = riduciDummy(lottoDummy, eccedenza);

					BigDecimal qta = null;
					if(getStatoAvanzamento() == StatoAvanzamento.PROVVISORIO) {
						qta = lottoDummy.getQtaPropostaEvasione().getQuantitaInUMPrm();
					}else if(getStatoAvanzamento() == StatoAvanzamento.DEFINITIVO) {
						qta = lottoDummy.getQtaAttesaEvasione().getQuantitaInUMPrm();
					}
					if (qta.compareTo(BigDecimal.ZERO) == 0) {
						righe.remove(lottoDummy);
						lottoDummy = null;
					}
				}

				if (eccedenza.compareTo(BigDecimal.ZERO) > 0) {
					for (DocumentoAcqRigaLottoPrm lotto : righe) {
						if (eccedenza.compareTo(BigDecimal.ZERO) <= 0) {
							break;
						}

						if (lotto == nuovo) {
							continue;		                
						}

						if (Lotto.LOTTO_DUMMY.equals(lotto.getIdLotto())) {
							continue;
						}

						BigDecimal qta = lotto.getQtaInUMPrm();

						if (qta.compareTo(BigDecimal.ONE) > 0) {
							BigDecimal riduzione = qta.subtract(BigDecimal.ONE).min(eccedenza);
							lotto.setQtaInUMPrm(qta.subtract(riduzione));
							lotto.setQtaInUMAcq(lotto.getQtaInUMPrm());
							eccedenza = eccedenza.subtract(riduzione);
						}
					}
				}
				if (eccedenza.compareTo(BigDecimal.ZERO) > 0) {
					throw new ThipException("Impossibile riallineare le quantità dei lotti");
				}
			}
		}
	}

	@SuppressWarnings("rawtypes")
	public QuantitaInUMRif sommaQuantita(List tot){
		QuantitaInUMRif totListaSpedita = new QuantitaInUMRif();
		QuantitaInUMRif zero = new QuantitaInUMRif();
		zero.azzera();
		totListaSpedita.azzera();
		for (int i=0; i<tot.size(); i++){
			if (tot.get(i)!=null){
				QuantitaInUMRif qta = (QuantitaInUMRif)tot.get(i);
				if (qta!=null && qta.compareTo(zero)!=0)
					totListaSpedita = totListaSpedita.add(qta);
			}
		}
		return totListaSpedita;
	}


	@SuppressWarnings("rawtypes")
	public DocumentoRigaLotto dammiLottoDummy(List lottiOrd){
		List lotti = lottiOrd;
		if (lottiOrd == null)
			lotti = this.getRigheLotto();

		Iterator it = lotti.iterator();
		while (it.hasNext()){
			DocumentoRigaLotto docL = (DocumentoRigaLotto) it.next();
			if (docL != null){
				if (docL.getIdLotto().equals(Lotto.LOTTO_DUMMY)){
					return docL;
				}
			}
		}
		return null;
	}

	public BigDecimal riduciDummy(DocumentoAcqRigaLottoPrm dummy, BigDecimal eccedenza) {
		if (dummy == null || eccedenza.compareTo(BigDecimal.ZERO) <= 0) {
			return eccedenza;
		}
		BigDecimal qta = dummy.getServizioQta().getQuantitaInUMPrm();
		BigDecimal riduzione = qta.min(eccedenza);
		BigDecimal nuovaQta = qta.subtract(riduzione);

		dummy.setQtaInUMPrm(nuovaQta);
		dummy.setQtaInUMAcq(nuovaQta);

		QuantitaInUMRif qtaUnitario = new QuantitaInUMRif(nuovaQta,new BigDecimal(0),new BigDecimal(0));
		qtaUnitario.setQuantitaInUMRif(getArticolo().convertiUMArrotondate(nuovaQta, getUMPrm(), getUMRif(), getArticoloVersRichiesta()));
		if(getUMSec() != null)
			qtaUnitario.setQuantitaInUMSec(getArticolo().convertiUMArrotondate(qtaUnitario.getQuantitaInUMPrm(), getUMPrm(), getUMSec(), getArticoloVersRichiesta()));
		if(getStatoAvanzamento() == StatoAvanzamento.DEFINITIVO)
			dummy.setQtaAttesaEvasione(dummy.getQtaAttesaEvasione().add(qtaUnitario));
		else
			dummy.setQtaPropostaEvasione(dummy.getQtaPropostaEvasione().add(qtaUnitario));

		return eccedenza.subtract(riduzione);
	}

	public BigDecimal riduciLottiEsistenti(List<DocumentoAcqRigaLottoPrm> lotti,
			BigDecimal eccedenza) {
		for (DocumentoAcqRigaLottoPrm lotto : lotti) {
			if (eccedenza.compareTo(BigDecimal.ZERO) <= 0) break;
			if (Lotto.LOTTO_DUMMY.equals(lotto.getIdLotto())) continue;
			BigDecimal qta = lotto.getQtaInUMPrm();
			if (qta.compareTo(BigDecimal.ONE) > 0) {
				BigDecimal riduzione = qta.subtract(BigDecimal.ONE).min(eccedenza);
				lotto.setQtaInUMPrm(qta.subtract(riduzione));
				lotto.setQtaInUMAcq(lotto.getQtaInUMPrm());
				eccedenza = eccedenza.subtract(riduzione);
			}
		}
		return eccedenza;
	}

	public BigDecimal riduciLotto(DocumentoAcqRigaLottoPrm lotto,
			BigDecimal eccedenza) {
		if (eccedenza.compareTo(BigDecimal.ZERO) <= 0) {
			return eccedenza;
		}
		BigDecimal qta = lotto.getQtaInUMPrm();
		if (qta.compareTo(BigDecimal.ONE) > 0) {
			BigDecimal riduzione = qta.subtract(BigDecimal.ONE).min(eccedenza);
			lotto.setQtaInUMPrm(qta.subtract(riduzione));
			lotto.setQtaInUMAcq(lotto.getQtaInUMPrm());
			eccedenza = eccedenza.subtract(riduzione);
		}
		return eccedenza;
	}

	@SuppressWarnings({ "unchecked", "rawtypes" })
	public List costruisciDocumentoAcquistoRigaLottoPrmListSelezioneMultipla() {
		List lotti = new ArrayList();
		Iterator<String> chiaviSelezionati = SelezioneMultiplaLottoTestori.getListLottiSelezioneMultipla(getChiaviLottiMultSel()).iterator();
		while(chiaviSelezionati.hasNext()) {
			String lottoKey = (String)chiaviSelezionati.next();
			Lotto lt;
			try {
				lt = (Lotto) Lotto.elementWithKey(Lotto.class, lottoKey, PersistentObject.NO_LOCK);
				if(lt != null) { 
					List saldi = it.testori.thip.vendite.documentoVE.web.YRecuperaQuantitaLotto.getSaldiMag(getIdAzienda(),
							(getIdMagazzino()),
							getIdArticolo(), getIdVersioneRcs(), getIdConfigurazione(), lt.getCodiceLotto(), null,
							MovimentoMagazzino.LOTTO);
					if(saldi.size() > 0) {
						SaldoMagLotto saldoMagLotto = (SaldoMagLotto) saldi.get(0);
						BigDecimal giacenza = saldoMagLotto.getDatiSaldo().getQtaGiacenzaUMPrim();
						if(giacenza.compareTo(BigDecimal.ZERO) > 0) {
							DocumentoAcqRigaLottoPrm rigaLotto = (DocumentoAcqRigaLottoPrm)creaLotto();
							rigaLotto.setFather(this);
							rigaLotto.setLotto(lt);
							rigaLotto.setIdArticolo(getIdArticolo());

							//rigaLotto.setQtaInUMPrm(giacenza);
							//rigaLotto.setQtaInUMAcq(giacenza);

							QuantitaInUMRif qtaUnitario = new QuantitaInUMRif(giacenza,new BigDecimal(0),new BigDecimal(0));
							qtaUnitario.setQuantitaInUMRif(getArticolo().convertiUMArrotondate(giacenza, getUMPrm(), getUMRif(), getArticoloVersRichiesta()));
							if(getUMSec() != null)
								qtaUnitario.setQuantitaInUMSec(getArticolo().convertiUMArrotondate(qtaUnitario.getQuantitaInUMPrm(), getUMPrm(), getUMSec(), getArticoloVersRichiesta()));
							if(getStatoAvanzamento() == StatoAvanzamento.DEFINITIVO)
								rigaLotto.setQtaAttesaEvasione(rigaLotto.getQtaAttesaEvasione().add(qtaUnitario));
							else
								rigaLotto.setQtaPropostaEvasione(rigaLotto.getQtaPropostaEvasione().add(qtaUnitario));

							lotti.add(rigaLotto);
						}
					}
				}
			}catch (SQLException e) {
				e.printStackTrace(Trace.excStream);
			}
		}
		return lotti;
	}
	//72492 >

	// Fix 72XXX inizio
	@SuppressWarnings({ "unchecked", "rawtypes" })
	@Override
	public ErrorMessage checkQuadraturaLotti() {
		if (isOnDB() && getLavEsterna()
				&& ((DocumentoAcquisto)getTestata()).getCausale().getAzioneMagazzino() == AzioneMagazzino.ENTRATA) {
			ArrayList arr1 = (ArrayList)this.getRigheLotto();
			if (getArticolo().getArticoloDatiMagaz().isArticLotto()){
				ArrayList arr = new ArrayList();
				for(int j=0; j<arr1.size(); j++){
					DocumentoRigaLotto rigalotto = (DocumentoRigaLotto)arr1.get(j);
					if (rigalotto!=null)
						if (getStatoAvanzamento()==StatoAvanzamento.DEFINITIVO &&
						rigalotto.getIdLotto() != null &&
						!rigalotto.getIdLotto().equals(Lotto.LOTTO_DUMMY)){
							arr.add(rigalotto);
						}
						else if (getStatoAvanzamento()!=StatoAvanzamento.DEFINITIVO || isControlloLottoDummyDaEscludere()){
							arr.add(rigalotto);
						}
				}
				Map mLotto = caricaLeQuantitaLotto(arr);
				Map mQuantita = cariaLeQuantitaBig();
				String valCtrl = "1";
				if (getStatoAvanzamento()==StatoAvanzamento.DEFINITIVO && !this.isCollegataAMagazzino()) {
					valCtrl = "2";
				}else if (getStatoAvanzamento()==StatoAvanzamento.DEFINITIVO && this.isCollegataAMagazzino()) {
					valCtrl = "3";
				}

				//..Se le quantita' non sono uguali le sistemo io portando la somma dei lotti sulla riga
				List tot = (ArrayList)mLotto.get(valCtrl);
				if (!controlloQuadraturaQuantita((QuantitaInUMRif)mQuantita.get(valCtrl),tot)) {
					QuantitaInUMRif totListaSpedita = new QuantitaInUMRif();
					QuantitaInUMRif zero = new QuantitaInUMRif();
					zero.azzera();
					totListaSpedita.azzera();
					for (int i=0; i<tot.size(); i++){
						if (tot.get(i)!=null){
							QuantitaInUMRif qta = (QuantitaInUMRif)tot.get(i);
							if (qta!=null && qta.compareTo(zero)!=0)
								totListaSpedita = totListaSpedita.add(qta);
						}
					}
					if(totListaSpedita.getQuantitaInUMRif().compareTo(BigDecimal.ZERO) > 0)
						setQtaInUMAcq(totListaSpedita.getQuantitaInUMRif());
					if(totListaSpedita.getQuantitaInUMPrm().compareTo(BigDecimal.ZERO) > 0)
						setQtaInUMPrm(totListaSpedita.getQuantitaInUMPrm());
				}
			}
		}
		return super.checkQuadraturaLotti();
	}

	@SuppressWarnings("rawtypes")
	public boolean controlloQuadraturaQuantita(QuantitaInUMRif big, List tot){

		QuantitaInUMRif totale = new QuantitaInUMRif();
		totale.azzera();
		if (big!=null && big.compareTo(totale)!=0)
			totale = big;


		QuantitaInUMRif totListaSpedita = new QuantitaInUMRif();
		QuantitaInUMRif zero = new QuantitaInUMRif();
		zero.azzera();
		totListaSpedita.azzera();
		for (int i=0; i<tot.size(); i++){
			if (tot.get(i)!=null){
				QuantitaInUMRif qta = (QuantitaInUMRif)tot.get(i);
				if (qta!=null && qta.compareTo(zero)!=0)
					totListaSpedita = totListaSpedita.add(qta);
			}
		}

		if (totale.compareTo(totListaSpedita)!= 0)
			return false;
		return true;
	}
	// Fix 72XXX fine

	@Override
	public boolean hasGestioneAFloorStock(AttivitaEsecMateriale attMateriale) {
		boolean hasGestioneAFloorStock = super.hasGestioneAFloorStock(attMateriale);
		//72320 <
		if(attMateriale != null
				&& attMateriale.getArticolo() != null
				&& ((YArticolo)attMateriale.getArticolo()).isFloorStockContoLavoro()) {
			hasGestioneAFloorStock = true;
		}
		//72320 >
		return hasGestioneAFloorStock;
	}

	@Override
	protected DocumentoOrdineRiga generaRigaSecondaria(EsplosioneNodo datiRigaSec, int sequenza) throws SQLException {
		DocumentoOrdineRiga rigaSec = super.generaRigaSecondaria(datiRigaSec, sequenza);
		//72320 <
		if(rigaSec != null
				&& rigaSec.getArticolo() != null
				&& ((YArticolo)rigaSec.getArticolo()).isFloorStockContoLavoro()) {
			rigaSec = null;
		}
		//72320 >
		return rigaSec;
	}

	@Override
	public DocumentoOrdineRiga generaRigaSecondariaModello(EspNodoArticoloBase datiRigaSec, int sequenza)
			throws SQLException {
		DocumentoOrdineRiga rigaSec = super.generaRigaSecondariaModello(datiRigaSec, sequenza);
		//72320 <
		if(rigaSec != null
				&& rigaSec.getArticolo() != null
				&& ((YArticolo)rigaSec.getArticolo()).isFloorStockContoLavoro()) {
			rigaSec = null;
		}
		//72320 >
		return rigaSec;
	}

	@Override
	protected void creaLottiAutomatici() {
		char tipoProvenienza = getLavEsterna() ? CreaLottiTestoriUtils.CONTO_LAVORO : CreaLottiTestoriUtils.ACQUISTO;
		if(!CreaLottiTestoriUtils.isArticoloGestioneLottiTestori(getArticolo(), tipoProvenienza)) {
			super.creaLottiAutomatici();
		}else if(CreaLottiTestoriUtils.isArticoloGestioneSubbiFeltri(getArticolo(), tipoProvenienza)
				&& getArticolo().getArticoloDatiMagaz().getGenAutLotAcq() == ArticoloDatiMagaz.CREA_DA_DOCUMENTO) {
			try {
				creaLottiAutomaticiTestori();
			} catch (ThipException e) {
				e.printStackTrace(Trace.excStream);
			}
		}else {
			controllaProponiPresenzaLottoDummy();
			//setStatoAvanzamento(StatoAvanzamento.PROVVISORIO); fix 72018 remmare
		}
	}

	@SuppressWarnings({ "unchecked", "rawtypes" })
	protected void creaLottiAutomaticiTestori() throws ThipException {
		char tipoProvenienza = getLavEsterna() ? CreaLottiTestoriUtils.CONTO_LAVORO : CreaLottiTestoriUtils.ACQUISTO;
		//.Controllo che sulla riga secondaria sia presente un lotto non DUMMY
		//		boolean trovato = false;
		String idLottoSottoPezza = null; //72320
		if(CreaLottiTestoriUtils.isArticoloGestionePezze(getArticolo(), tipoProvenienza)) {
			Iterator iterRigheSec = getRigheSecondarie().iterator();
			while(iterRigheSec.hasNext()) {
				DocumentoAcqRigaSec rigaSec = (DocumentoAcqRigaSec) iterRigheSec.next();
				Iterator iterLots = rigaSec.getRigheLotto().iterator();
				while(iterLots.hasNext()) {
					DocumentoAcqRigaLottoSec rl = (DocumentoAcqRigaLottoSec) iterLots.next();
					if(!rl.getIdLotto().equals(Lotto.LOTTO_DUMMY)) {
						//						trovato = true;
						idLottoSottoPezza = rl.getIdLotto(); //72320
					}
				}
			}
			//			if(!trovato && tipoProvenienza != CreaLottiTestoriUtils.CONTO_LAVORO) { //72320
			//				throw new ThipException("Per poter creare il lotto della riga primaria va prima indicato il lotto sulla riga secondaria");
			//			}
		}
		CreaLottiTestoriUtils pal = getCreaProposizioneAutLottoTestori();
		//72320 Inizio <
		if(CreaLottiTestoriUtils.isArticoloGestionePezze(getArticolo(), tipoProvenienza)
				/*&& tipoProvenienza == CreaLottiTestoriUtils.CONTO_LAVORO*/) {
			pal.setGeneraCodiceLottoAutomatico(false);
			String idLotto;
			String lottoPrm = null;
			Iterator iterLotti = getRigheLotto().iterator();
			while(iterLotti.hasNext()) {
				DocumentoAcqRigaLottoPrm docAcqRigLotPrm = (DocumentoAcqRigaLottoPrm) iterLotti.next();
				if(!docAcqRigLotPrm.getIdLotto().equals(LOTTO_DUMMY)) {
					lottoPrm = docAcqRigLotPrm.getIdLotto();
					break;
				}
			}
			//..Gestione della creazione lotto per le pezze
			//.. 1 - se e' il primo lotto della riga primaria e ho il codice della sotto pezza (riga secondaria) allora compongo il codice con quella sotto pezza
			//.. 2 - se non e' il primo lotto della riga primaria allora calcolo il prossimo progressivo partendo da quel lotto
			//.. 3 - se e' il primo lotto della riga primaria ma non ho il codice della sotto pezza genero il primo lotto attaccandoci 01
			try {
				DocumentoOrdineRigaLotto unicoLottoEff = getUnicoLottoEffettivo();
				if(unicoLottoEff == null && idLottoSottoPezza != null) {
					if(idLottoSottoPezza.length() > 8) {
						idLottoSottoPezza = idLottoSottoPezza.substring(0,8);
					}
					String nuovoProgressivo = CreaLottiTestoriUtils.getMaxProgressivoPezzeFromLotto(getIdAzienda(), idLottoSottoPezza);
					idLotto = idLottoSottoPezza + nuovoProgressivo;
					pal.setIdLotto(idLotto);
				}else if(lottoPrm != null) {
					if(lottoPrm.length() > 8) {
						lottoPrm = lottoPrm.substring(0,8);
					}
					String nuovoProgressivo = CreaLottiTestoriUtils.getMaxProgressivoPezzeFromLotto(getIdAzienda(), lottoPrm);
					pal.setIdLotto(lottoPrm + nuovoProgressivo);
				}else {
					idLotto = CreaLottiTestoriUtils.buildNextIdProgressivoLotto(YArticoloDatiMagaz.SUBBIO, tipoProvenienza);
					idLotto = idLotto + String.format("%0" + 2 + "d", 1);
					pal.setIdLotto(idLotto);
				}
			} catch (SQLException e) {
				e.printStackTrace(Trace.excStream);
			}
		}
		//72320 Fine >
		List lottiAuto = pal.creaLottiAutomatici();
		if(lottiAuto != null && !lottiAuto.isEmpty()) {
			getRigheLotto().clear();  
			for (int j = 0; j < lottiAuto.size(); j++) {
				Lotto lt = (Lotto)lottiAuto.get(j);
				DocumentoAcqRigaLottoPrm lotto = (DocumentoAcqRigaLottoPrm)Factory.createObject(DocumentoAcqRigaLottoPrm.class);
				lotto.setFather(this);
				lotto.setIdAzienda(getIdAzienda());
				lotto.setIdArticolo(lt.getCodiceArticolo());
				lotto.setIdLotto(lt.getCodiceLotto());
				lotto.setQtaAttesaEvasione(lotto.getQtaAttesaEvasione().add(getQtaAttesaEvasione()));
				lotto.setQtaPropostaEvasione(lotto.getQtaPropostaEvasione().add(getQtaPropostaEvasione()));
				getRigheLotto().add(lotto);
			}
		}
	}

	@SuppressWarnings("rawtypes")
	public CreaLottiTestoriUtils getCreaProposizioneAutLottoTestori() {
		BigDecimal qta = new BigDecimal("0");
		if (getStatoAvanzamento() == StatoAvanzamento.PROVVISORIO && getQtaPropostaEvasione() != null){
			qta = getQtaPropostaEvasione().getQuantitaInUMPrm();
		}
		if (getStatoAvanzamento() == StatoAvanzamento.DEFINITIVO && getQtaAttesaEvasione() != null){
			qta = getQtaAttesaEvasione().getQuantitaInUMPrm();
		}
		List lottiOrig = new ArrayList();
		char tipo = PersDatiMagazzino.TIPO_ACQ;
		if(getCausaleRiga().isLavEsterna())
			tipo = PersDatiMagazzino.TIPO_CL;
		return CreaLottiTestoriUtils.creaProposizioneAutLotto(tipo,
				getNumeroDocumento(),
				getAnnoDocumento(),
				getTestata().getDataDocumento(),
				getNumeroRigaDocumento(),
				null,
				getIdArticolo(),
				getIdVersioneSal(),
				getIdEsternoConfig(),
				getIdMagazzino(),
				getIdCommessa(),
				getIdFornitore(),
				PersDatiMagazzino.CREA_DA_DOCUMENTO,
				lottiOrig,
				null,
				null,
				qta);
	}

	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void controllaProponiPresenzaLottoDummy() {
		Iterator i = getRigheLotto().iterator();
		boolean lottoDummyPresente = false;
		DocumentoRigaLotto lottoDummy = null;
		QuantitaInUMRif totaleQtaAttesaLotti = (QuantitaInUMRif)Factory.createObject(QuantitaInUMRif.class);
		QuantitaInUMRif totaleQtaPropostaLotti = (QuantitaInUMRif)Factory.createObject(QuantitaInUMRif.class);
		totaleQtaAttesaLotti.azzera();
		totaleQtaPropostaLotti.azzera();
		boolean quadratura = true;

		while (i.hasNext())
		{
			DocumentoRigaLotto rigaLotto = (DocumentoRigaLotto)i.next();
			if (rigaLotto!=null){
				if (rigaLotto.getIdLotto().equals(LOTTO_DUMMY))
				{
					lottoDummyPresente = true;
					lottoDummy = rigaLotto;
				}
				else {
					if (rigaLotto.getQtaAttesaEvasione().getQuantitaInUMPrm()!=null)
						totaleQtaAttesaLotti=totaleQtaAttesaLotti.add(rigaLotto.getQtaAttesaEvasione());
					if(rigaLotto.getQtaPropostaEvasione().getQuantitaInUMPrm()!=null)
						totaleQtaPropostaLotti=totaleQtaPropostaLotti.add(rigaLotto.getQtaPropostaEvasione());
				}
			}
		}
		quadratura = controllaQuadraturaQtaLotti(totaleQtaPropostaLotti, totaleQtaAttesaLotti);
		if (getRigheLotto().isEmpty() && quadratura &&
				getServizioQta().getQuantitaInUMRif().compareTo(ZERO_DEC) == 0){
			quadratura = false;
		}

		if (!quadratura){
			DocumentoRigaLotto lottoEffettivo = (DocumentoRigaLotto)getUnicoLottoEffettivo();
			if (lottoEffettivo != null && !getArticolo().getArticoloDatiMagaz().isLottoUnitario()){
				if (this.getStatoAvanzamento()==StatoAvanzamento.PROVVISORIO){
					lottoEffettivo.setQtaPropostaEvasione(getQtaPropostaEvasione());
				}
				if (this.getStatoAvanzamento()==StatoAvanzamento.DEFINITIVO){
					lottoEffettivo.setQtaAttesaEvasione(getQtaAttesaEvasione());
				}
			}
			else{
				if (!lottoDummyPresente){
					lottoDummy = this.creaLottoDummy();
				}
				if (this.getStatoAvanzamento()==StatoAvanzamento.PROVVISORIO &&
						(!totaleQtaPropostaLotti.isZero() || lottoDummy.getQtaPropostaEvasione().compareTo(getQtaPropostaEvasione())!=0 ||
						(this.getOldRiga()!=null && getStatoAvanzamento()!=this.getOldRiga().getStatoAvanzamento()))){
					lottoDummy.setQtaPropostaEvasione(getQtaPropostaEvasione().subtract(totaleQtaPropostaLotti));
				}
				if (this.getStatoAvanzamento()==StatoAvanzamento.DEFINITIVO &&
						(!totaleQtaAttesaLotti.isZero() || lottoDummy.getQtaAttesaEvasione().compareTo(getQtaAttesaEvasione())!=0 ||
						(this.getOldRiga()!=null && this.getStatoAvanzamento()!=this.getOldRiga().getStatoAvanzamento()))){
					lottoDummy.setQtaAttesaEvasione(getQtaAttesaEvasione().subtract(totaleQtaAttesaLotti));
				}
				if (!lottoDummyPresente)
					getRigheLotto().add(lottoDummy);
			}
		}else {
			getRigheLotto().remove(lottoDummy);
		}
	}

	public void setEqual(Copyable obj) throws CopyException {
		super.setEqual(obj);
	}

	/**
	 *	70637	DSSOF3	Prima stesura:
	 * 	
	 * 			 Metodo per reperire il movimento di magazzino della riga acquisto.
	 * @param docAcqRig
	 * @return
	 */
	@SuppressWarnings({ "static-access", "rawtypes" })
	public MovimentoMagazzino getRigaMovimentoMagazzino(YDocumentoAcqRigaPrm docAcqRig) {
		MovimentoMagazzino movimentoMagazzino = null;
		try {
			String where = "R_AZIENDA = '"+Azienda.getAziendaCorrente()+"' AND R_ANNO_FISCALE = '" + this.getAnnoDocumento() + "' AND NUMERATORE_DOC = '" + this.getNumeroDocumento() + "' "
					+ "AND NUM_RIGA_DOC = '" + this.getNumeroRigaDocumento() + "' AND NUM_DET_RIGA_DOC = '" + this.getDettaglioRigaDocumento() + "' "
					+ "AND R_CAU_MOV_MAG = '" + this.getCausaleRiga().getIdCauMagazzino() + "'";
			List movimentiMagazzino = movimentoMagazzino.retrieveList(where, "", false);
			Iterator iterMovimenti = movimentiMagazzino.iterator(); 
			while(iterMovimenti.hasNext()) {
				movimentoMagazzino = (MovimentoMagazzino) iterMovimenti.next();
				break;
			}
		}catch(Exception e) {
			e.printStackTrace();
		}
		return movimentoMagazzino;
	}

	public static List<YDocumentoAcqRigaPrm> getListaRigheDaKeys(String[] chiavi){
		List<YDocumentoAcqRigaPrm> ret = new ArrayList<YDocumentoAcqRigaPrm>();
		for(int i = 0; i < chiavi.length; i++) {
			try {
				YDocumentoAcqRigaPrm riga = (YDocumentoAcqRigaPrm) YDocumentoAcqRigaPrm.elementWithKey(YDocumentoAcqRigaPrm.class, chiavi[i], 0);
				if(riga != null)
					ret.add(riga);
			} catch (SQLException e) {
				e.printStackTrace();
			}
		}
		return ret;
	}

	//72572 <
	@SuppressWarnings("unchecked")
	public DocumentoAcqRigaLottoPrm getLottoDummy(){
		List<DocumentoAcqRigaLottoPrm> righeLottoPrm = getRigheLotto();
		if(righeLottoPrm != null && !righeLottoPrm.isEmpty()) {
			for(DocumentoAcqRigaLottoPrm riga : righeLottoPrm) {
				if(riga.getIdLotto().equals(Lotto.LOTTO_DUMMY)) {
					return riga;
				}
			}
		}
		return null ; 
	}
	//72572 >
}