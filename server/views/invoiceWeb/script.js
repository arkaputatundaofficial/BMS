const invoiceData = JSON.parse(
  document.getElementById("invoice-data").textContent,
);

function formatDateTimeForFilename(d = new Date()) {
  const pad = (n) => String(n).padStart(2, "0");
  const yyyy = d.getFullYear();
  const mm = pad(d.getMonth() + 1);
  const dd = pad(d.getDate());
  const hh = pad(d.getHours());
  const min = pad(d.getMinutes());
  const ss = pad(d.getSeconds());
  return `${yyyy}-${mm}-${dd}_${hh}-${min}-${ss}`;
}

async function downloadPDF() {
  const downloadBtn = document.querySelector(".btn");
  const originalContent = downloadBtn ? downloadBtn.innerHTML : "";

  if (downloadBtn) {
    downloadBtn.disabled = true;
    downloadBtn.innerText = "Generating PDF...";
  }

  try {
    const root = document.getElementById("invoice-template-root");
    if (!root) {
      throw new Error("Printable invoice root element not found");
    }

    const rawId = invoiceData.bill_id || invoiceData.id || "N/A";
    const dt = formatDateTimeForFilename();
    const filename = `invoice #${rawId}_${dt}.pdf`;

    document.body.classList.add("exporting-pdf");

    const opt = {
      margin: [10, 10, 10, 10], // mm margins for A4 (balanced on all sides)
      filename: filename,
      image: { type: "jpeg", quality: 0.98 },
      html2canvas: {
        scale: 2,
        useCORS: true,
        letterRendering: true,
        logging: false,
        scrollX: 0,
        scrollY: 0,
        windowWidth: document.documentElement.clientWidth
      },
      jsPDF: {
        unit: "mm",
        format: "a4",
        orientation: "portrait"
      },
      pagebreak: {
        mode: ["avoid-all", "css", "legacy"],
        avoid: [
          ".item-row",
          "tr",
          ".invoice-header",
          ".details-section",
          ".details-card",
          ".summary-container",
          ".totals-side",
          ".notes-side",
          ".thank-you-box",
          ".invoice-footer"
        ]
      }
    };

    await html2pdf().set(opt).from(root).save();
  } catch (err) {
    console.error("PDF generation failed:", err);
    window.print();
  } finally {
    document.body.classList.remove("exporting-pdf");
    if (downloadBtn) {
      downloadBtn.disabled = false;
      downloadBtn.innerHTML = originalContent;
    }
  }
}

window.downloadPDF = downloadPDF;

// DOM Initializer to update labels and hide zero values across web and print templates
(function () {
  window.addEventListener("DOMContentLoaded", () => {
    let coinsRedeemed = 0;
    let coinsEarned = 0;
    if (invoiceData.coins_log) {
      const parts = String(invoiceData.coins_log).split(",");
      for (const part of parts) {
        const trimmed = part.trim();
        if (trimmed.startsWith("-")) {
          coinsRedeemed = parseInt(trimmed.substring(1)) || 0;
        } else if (trimmed.startsWith("+")) {
          coinsEarned = parseInt(trimmed.substring(1)) || 0;
        }
      }
    }

    if (coinsRedeemed > 0) {
      const coinLabel = document.getElementById("label-coin-discount");
      if (coinLabel) coinLabel.innerText = `Coins Redeemed (${coinsRedeemed})`;
      const tplCoinLabel = document.getElementById("tpl-coin-discount-label");
      if (tplCoinLabel) tplCoinLabel.innerText = `Coins Redeemed (${coinsRedeemed})`;
    }

    if (coinsEarned > 0) {
      const coinsEarnedEl = document.getElementById("val-coins-earned");
      if (coinsEarnedEl) coinsEarnedEl.innerText = `+${coinsEarned}`;
      const tplCoinsEarnedEl = document.getElementById("tpl-coins-earned");
      if (tplCoinsEarnedEl) tplCoinsEarnedEl.innerText = `+ ${coinsEarned}`;
    }

    // Toggle discount rows in web view
    const rowGlobal = document.getElementById("row-global-discount");
    if (rowGlobal && !(invoiceData.percentage_discount > 0)) {
      rowGlobal.classList.add("is-hidden");
    }

    const rowCoin = document.getElementById("row-coin-discount");
    if (rowCoin && !(invoiceData.coin_discount > 0)) {
      rowCoin.classList.add("is-hidden");
    }

    const rowManual = document.getElementById("row-manual-discount");
    if (rowManual && !(invoiceData.additional_discount > 0)) {
      rowManual.classList.add("is-hidden");
    }

    const rowEarned = document.getElementById("row-coins-earned");
    if (rowEarned && !(coinsEarned > 0)) {
      rowEarned.classList.add("is-hidden");
    }

    // Toggle discount rows in print template
    const tplRowGlobal = document.getElementById("tpl-row-global-discount");
    if (tplRowGlobal && invoiceData.percentage_discount > 0) {
      tplRowGlobal.classList.remove("is-hidden");
    }

    const tplRowCoin = document.getElementById("tpl-row-coin-discount");
    if (tplRowCoin && invoiceData.coin_discount > 0) {
      tplRowCoin.classList.remove("is-hidden");
    }

    const tplRowManual = document.getElementById("tpl-row-manual-discount");
    if (tplRowManual && invoiceData.additional_discount > 0) {
      tplRowManual.classList.remove("is-hidden");
    }

    const tplRowEarned = document.getElementById("tpl-row-coins-earned");
    if (tplRowEarned && coinsEarned > 0) {
      tplRowEarned.classList.remove("is-hidden");
    }
  });
})();

// Auto-print check or direct auto-download trigger
(function () {
  const urlParams = new URLSearchParams(window.location.search);
  if (urlParams.get("print") === "1") {
    setTimeout(() => {
      window.print();
    }, 400);
  } else if (
    invoiceData.prompt_download === true ||
    urlParams.get("download") === "1" ||
    urlParams.get("download") === "true"
  ) {
    setTimeout(() => {
      downloadPDF();
    }, 500);
  }
})();
