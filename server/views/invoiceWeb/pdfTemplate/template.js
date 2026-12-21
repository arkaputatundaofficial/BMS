// Population function to inject invoice data into the template DOM without inline styles
window.populateTemplate = function (data) {
  if (!data) return;

  const formatCurrency = (val) => "₹" + (Number(val) || 0).toFixed(2);
  const formatDate = (dateStr) => {
    const d = dateStr ? new Date(dateStr) : new Date();
    return d.toLocaleDateString("en-US", {
      year: "numeric",
      month: "short",
      day: "numeric",
    });
  };

  // Metadata
  const invoiceIdEl = document.getElementById("tpl-invoice-id");
  if (invoiceIdEl) {
    const displayId = data.bill_id || data.id || "N/A";
    invoiceIdEl.textContent = "#" + displayId;
    document.title = "Invoice #" + displayId;
  }

  const dateEl = document.getElementById("tpl-invoice-date");
  if (dateEl) dateEl.textContent = formatDate(data.created_at);

  const modeEl = document.getElementById("tpl-payment-mode");
  if (modeEl) modeEl.textContent = (data.payment_mode || "CASH").toUpperCase();

  // Customer
  const customerName =
    data.customer_name ||
    (data.customers && data.customers.name) ||
    "Valued Customer";
  const customerPhone =
    data.customer_phone || (data.customers && data.customers.phone) || "N/A";

  const nameEl = document.getElementById("tpl-customer-name");
  if (nameEl) nameEl.textContent = customerName;

  const phoneEl = document.getElementById("tpl-customer-phone");
  if (phoneEl) phoneEl.textContent = "Phone: " + customerPhone;

  // Items
  const itemsBody = document.getElementById("tpl-items-body");
  if (itemsBody) {
    itemsBody.innerHTML = "";
    const items = data.items || [];
    items.forEach((item, index) => {
      const row = document.createElement("tr");
      row.className = "item-row";

      const tdNum = document.createElement("td");
      tdNum.className = "col-num text-center";
      tdNum.textContent = String(index + 1);

      const tdDesc = document.createElement("td");
      tdDesc.className = "col-desc text-left";
      tdDesc.textContent = item.item_name || "Item";

      const tdQty = document.createElement("td");
      tdQty.className = "col-qty text-center";
      tdQty.textContent = String(item.qty || 1);

      const tdPrice = document.createElement("td");
      tdPrice.className = "col-price text-right";
      tdPrice.textContent = formatCurrency(item.unit_price);

      const tdTotal = document.createElement("td");
      tdTotal.className = "col-total text-right";
      tdTotal.textContent = formatCurrency(item.line_total);

      row.appendChild(tdNum);
      row.appendChild(tdDesc);
      row.appendChild(tdQty);
      row.appendChild(tdPrice);
      row.appendChild(tdTotal);
      itemsBody.appendChild(row);
    });
  }

  // Subtotal
  const subtotalEl = document.getElementById("tpl-subtotal");
  if (subtotalEl) subtotalEl.textContent = formatCurrency(data.subtotal);

  // Global discount
  const pctDiscount = Number(data.percentage_discount) || 0;
  const globalRow = document.getElementById("tpl-row-global-discount");
  const globalVal = document.getElementById("tpl-global-discount");
  if (globalRow && globalVal) {
    if (pctDiscount > 0) {
      globalVal.textContent = "-" + formatCurrency(pctDiscount);
      globalRow.classList.remove("is-hidden");
    } else {
      globalRow.classList.add("is-hidden");
    }
  }

  // Coins log parse
  let coinsRedeemed = 0;
  let coinsEarned = 0;
  if (data.coins_log) {
    const parts = String(data.coins_log).split(",");
    for (const part of parts) {
      const trimmed = part.trim();
      if (trimmed.startsWith("-")) {
        coinsRedeemed = parseInt(trimmed.substring(1)) || 0;
      } else if (trimmed.startsWith("+")) {
        coinsEarned = parseInt(trimmed.substring(1)) || 0;
      }
    }
  }

  // Coin discount
  const coinDiscount = Number(data.coin_discount) || 0;
  const coinRow = document.getElementById("tpl-row-coin-discount");
  const coinVal = document.getElementById("tpl-coin-discount");
  const coinLabel = document.getElementById("tpl-coin-discount-label");
  if (coinRow && coinVal) {
    if (coinDiscount > 0) {
      if (coinLabel) {
        coinLabel.textContent =
          coinsRedeemed > 0
            ? "Coins Redeemed (" + coinsRedeemed + ")"
            : "Coins Redeemed";
      }
      coinVal.textContent = "-" + formatCurrency(coinDiscount);
      coinRow.classList.remove("is-hidden");
    } else {
      coinRow.classList.add("is-hidden");
    }
  }

  // Manual discount
  const manualDiscount = Number(data.additional_discount) || 0;
  const manualRow = document.getElementById("tpl-row-manual-discount");
  const manualVal = document.getElementById("tpl-manual-discount");
  if (manualRow && manualVal) {
    if (manualDiscount > 0) {
      manualVal.textContent = "-" + formatCurrency(manualDiscount);
      manualRow.classList.remove("is-hidden");
    } else {
      manualRow.classList.add("is-hidden");
    }
  }

  // Coins earned banner
  const coinsBanner = document.getElementById("tpl-row-coins-earned");
  const coinsValEl = document.getElementById("tpl-coins-earned");
  if (coinsBanner && coinsValEl) {
    if (coinsEarned > 0) {
      coinsValEl.textContent = "+ " + String(coinsEarned);
      coinsBanner.classList.remove("is-hidden");
    } else {
      coinsBanner.classList.add("is-hidden");
    }
  }

  // Grand Total
  const totalEl = document.getElementById("tpl-total");
  if (totalEl) totalEl.textContent = formatCurrency(data.total);
};

// Standalone and embedded PDF export function using html2pdf with multi-page handling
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

window.downloadPDF = async function () {
  const root = document.getElementById("invoice-template-root");
  if (!root) return;

  const invoiceIdEl = document.getElementById("tpl-invoice-id");
  const rawId = invoiceIdEl
    ? invoiceIdEl.textContent.replace(/^#/, "").trim()
    : "1";
  const dt = formatDateTimeForFilename();
  const filename = `invoice #${rawId}_${dt}.pdf`;

  document.title = `invoice #${rawId} ${dt}`;

  document.body.classList.add("exporting-pdf");
  const actionsBar = document.querySelector(".template-actions-bar");
  if (actionsBar) actionsBar.classList.add("is-hidden");

  const opt = {
    margin: [12, 14, 12, 14], // mm margins for A4
    filename: filename,
    image: { type: "jpeg", quality: 0.98 },
    html2canvas: {
      scale: 2,
      useCORS: true,
      letterRendering: true,
      logging: false,
      scrollY: 0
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
        ".coins-banner",
        ".thank-you-box",
        ".invoice-footer"
      ]
    }
  };

  try {
    await html2pdf().set(opt).from(root).save();
  } finally {
    document.body.classList.remove("exporting-pdf");
    const urlParams = new URLSearchParams(window.location.search);
    if (urlParams.get("embed") !== "1" && actionsBar) {
      actionsBar.classList.remove("is-hidden");
    }
  }
};

// Auto-initialize template with invoice data and handle query parameters
(function () {
  function init() {
    let invoicePayload = null;
    const dataEl = document.getElementById("template-invoice-data");
    if (dataEl && dataEl.textContent.trim()) {
      try {
        invoicePayload = JSON.parse(dataEl.textContent);
        window.populateTemplate(invoicePayload);
      } catch (err) {
        console.error("Failed to parse invoice JSON in template:", err);
      }
    }

    const urlParams = new URLSearchParams(window.location.search);
    const actionsBar = document.querySelector(".template-actions-bar");

    if (urlParams.get("embed") === "1" && actionsBar) {
      actionsBar.classList.add("is-hidden");
    }

    if (urlParams.get("print") === "1") {
      setTimeout(() => {
        window.print();
      }, 400);
    } else if (
      urlParams.get("download") === "1" ||
      urlParams.get("download") === "true" ||
      (invoicePayload && invoicePayload.prompt_download === true)
    ) {
      setTimeout(() => {
        window.downloadPDF();
      }, 500);
    }
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", init);
  } else {
    init();
  }
})();
