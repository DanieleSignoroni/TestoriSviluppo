package it.testori.thip.acquisti.documentoAC.web;

import java.io.IOException;

import javax.servlet.jsp.JspWriter;

import com.thera.thermfw.base.ResourceLoader;
import com.thera.thermfw.web.WebJSTypeList;

import it.testori.thip.magazzino.generalemag.CreaLottiTestoriUtils;
import it.thera.thip.acquisti.documentoAC.DocumentoAcquisto;
import it.thera.thip.acquisti.documentoAC.DocumentoAcquistoRiga;
import it.thera.thip.acquisti.documentoAC.web.DocumentoAcqRigaCompletaFormModifier;
import it.thera.thip.base.comuniVenAcq.AzioneMagazzino;
import it.thera.thip.base.documenti.StatoAvanzamento;

/**
 * <p></p>
 *
 * <p>
 * Company: Softre Solutions<br>
 * Author: Daniele Signoroni<br>
 * Date: 04/06/2025
 * </p>
 */

/*
 * Revisions:
 * Number   Date        Owner    Description
 * 71992    04/06/2025  DSSOF3   Prima stesura
 * 72014	26/06/2025	DSSOF3	 Gestione lotti pezze c/lav
 * 72242	09/12/2025	DSSOF3	 Gestione highlight tab lotto in creazione lotti pezze.
 * 72320	28/01/2026	DSSOF3	 Conto lavoro, aggiungere bottone crea lotti.
 * 72492	19/05/2026	DSSOF3	 Selezione multipla lotto.
 */

public class YDocumentoAcqRigaCompletaFormModifier extends DocumentoAcqRigaCompletaFormModifier {

	public static final String RES_FILE_LOTTI_TESTORI = "it.testori.thip.magazzino.generalemag.resources.LottiTestori";

	@Override
	public void writeHeadElements(JspWriter out) throws IOException {
		super.writeHeadElements(out);
		DocumentoAcquistoRiga docAcqRig =
				(DocumentoAcquistoRiga)getBODataCollector().getBo();
		char tipoProvenienza = docAcqRig.getLavEsterna() ? CreaLottiTestoriUtils.CONTO_LAVORO : CreaLottiTestoriUtils.ACQUISTO;
		boolean creaAuto = false;
		if(docAcqRig.isOnDB() && CreaLottiTestoriUtils.isArticoloGestionePezze(docAcqRig.getArticolo(), tipoProvenienza)
				&& ((DocumentoAcquisto)docAcqRig.getTestata()).getCausale().getAzioneMagazzino() == AzioneMagazzino.ENTRATA) { //.Entrata da C/Lav
			creaAuto = true;
		}
		out.println("<script>");
		out.println(" var creaLottiTestoriAutomatico = "+creaAuto+";");
		out.println("</script>");
		out.println(WebJSTypeList.getImportForJSLibrary("it/testori/thip/magazzino/generalemag/CreaLottiTestoriUtils.js", getServletEnvironment().getRequest()));
	}

	@Override
	public void writeFormEndElements(JspWriter out) throws IOException {
		super.writeFormEndElements(out);
		DocumentoAcquistoRiga docAcqRig =
				(DocumentoAcquistoRiga)getBODataCollector().getBo();
		char tipoProvenienza = docAcqRig.getLavEsterna() ? CreaLottiTestoriUtils.CONTO_LAVORO : CreaLottiTestoriUtils.ACQUISTO;
		if(docAcqRig.isOnDB() &&
				((CreaLottiTestoriUtils.isArticoloGestioneFilatiManufatti(docAcqRig.getArticolo(), tipoProvenienza)
						|| (CreaLottiTestoriUtils.isArticoloGestionePezze(docAcqRig.getArticolo(), tipoProvenienza) //72320
								&& ((DocumentoAcquisto)docAcqRig.getTestata()).getCausale().getAzioneMagazzino() == AzioneMagazzino.ENTRATA)))) { //72320
			out.println("<script>");
			out.println("function insertAfter(el, referenceNode) { referenceNode.parentNode.insertBefore(el, referenceNode.nextSibling);}");
			out.println("var btn = document.createElement('Button')");
			out.println("btn.innerHTML='"+ResourceLoader.getString(RES_FILE_LOTTI_TESTORI, "btnCreaLotti")+"';");
			out.println("btn.type='button';");
			out.println("btn.setAttribute('onclick','codificaLottiTestori()');");
			out.println("var ref = document.getElementById('AggiornaLotti');");
			out.println("btn.style.padding='0px 2px'");
			out.println("btn.style.marginLeft=10;");
			out.println("insertAfter(btn,ref);");
			out.println("</script>");
		}
		//72492 <
		if(docAcqRig.isOnDB() 
				&& docAcqRig.getLavEsterna()
				&& ((DocumentoAcquisto)docAcqRig.getTestata()).getCausale().getAzioneMagazzino() == AzioneMagazzino.USCITA
				&& docAcqRig.getStatoAvanzamento() == StatoAvanzamento.PROVVISORIO) {
			out.println("<script>");
			out.println("function insertAfter(el, referenceNode) { referenceNode.parentNode.insertBefore(el, referenceNode.nextSibling);}");
			out.println("var btn = document.createElement('Button')");
			out.println("btn.innerHTML='"+ResourceLoader.getString("it.testori.thip.magazzino.generalemag.resources.LottiTestori", "btnSelLottiMultiplo")+"';");
			out.println("btn.type='button';");
			out.println("btn.id='SelezionaLottiMultipliTestori';");
			out.println("btn.name='SelezionaLottiMultipliTestori';");
			out.println("btn.setAttribute('onclick','selezionaLottiMultipliTestori()');");
			out.println("var ref = document.getElementById('AggiornaLotti');");
			out.println("btn.style.padding='0px 2px'");
			out.println("btn.style.marginLeft=10;");
			out.println("insertAfter(btn,ref);");
			out.println("</script>");
		}
		//72492 >
	}

	@Override
	public void writeBodyEndElements(JspWriter out) throws IOException {
		super.writeBodyEndElements(out);
		//72242
		if(getServletEnvironment().getRequest().getSession().getAttribute("HighLightTabLotti") != null) {
			Boolean HighLightTabLotti = (Boolean) getServletEnvironment().getRequest().getSession().getAttribute("HighLightTabLotti");
			getServletEnvironment().getRequest().getSession().removeAttribute("HighLightTabLotti");
			if ((HighLightTabLotti!=null && HighLightTabLotti.booleanValue())){
				out.println("<script language='JavaScript1.2'>");
				out.println("setTimeout(MainTabbed.showTab('LottiTab'),500);");
				out.println("</script>");
			}
		}
		//72242
	}
}
