// The front end only shows data. All tariff and billing logic lives in the Java backend.
const $ = (id) => document.getElementById(id);
const money = (x) => "₹" + Number(x).toLocaleString("en-IN", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
const TYPE_NAME = { domestic: "Domestic", commercial: "Commercial", industrial: "Industrial" };
const EMPTY_SLIP = $("bill").innerHTML;

const getType = () => document.querySelector('input[name="type"]:checked').value;

// Prevent HTML injection from the name fields
function esc(s) {
  return String(s).replace(/[&<>"]/g, (c) =>
    ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" }[c]));
}

// Live "units used" readout between the two readings
function updateUsed() {
  const p = parseInt($("prev").value, 10);
  const c = parseInt($("curr").value, 10);
  $("used").textContent = (!isNaN(p) && !isNaN(c) && c >= p) ? `${c - p} units` : "–";
}

// GET /api/tariff -> slab table for the chosen connection type
async function renderTariff() {
  const type = getType();
  $("ratesTitle").textContent = `${TYPE_NAME[type]} rates (₹ per unit)`;
  try {
    const res = await fetch("/api/tariff?type=" + encodeURIComponent(type));
    const t = await res.json();

    let html = '<tr><th>Units</th><th class="n">Rate</th></tr>';
    t.slabs.forEach((s) => {
      const label = s.to === null ? `${s.from} and above` : `${s.from} to ${s.to}`;
      html += `<tr><td>${label}</td><td class="n">${money(s.rate)}</td></tr>`;
    });
    html += `<tr><td>Fixed charge</td><td class="n">${money(t.fixed)}</td></tr>`;
    html += `<tr><td>Electricity duty</td><td class="n">${t.dutyPercent}%</td></tr>`;
    $("tariff").innerHTML = html;
  } catch (e) {
    $("tariff").innerHTML = "<tr><td>Cannot reach the Java server. Start Server first.</td></tr>";
  }
}

// GET /api/calculate -> the Java backend returns the bill as JSON
async function calculate() {
  const prevR = $("prev").value;
  const currR = $("curr").value;
  const msg = $("msg");

  if (prevR === "" || currR === "") {
    msg.textContent = "Enter both meter readings.";
    return;
  }
  msg.textContent = "";

  try {
    const type = getType();
    const url = `/api/calculate?type=${encodeURIComponent(type)}&prev=${encodeURIComponent(prevR)}&curr=${encodeURIComponent(currR)}`;
    const res = await fetch(url);
    const b = await res.json();

    if (!res.ok) {
      msg.textContent = b.error;
      return;
    }

    const rows = b.lines.map((l) =>
      `<tr><td>Slab ${l.slab}</td><td class="n">${l.units} × ${money(l.rate)}</td><td class="n">${money(l.amount)}</td></tr>`).join("");

    const name = $("name").value.trim() || "Not entered";
    const cid = $("cid").value.trim() || "No number";

    $("bill").innerHTML = `
      <div class="slip-head"><span>Electricity bill</span><span>${esc(cid)}</span></div>
      <dl class="meta">
        <div><dt>Consumer</dt><dd>${esc(name)}</dd></div>
        <div><dt>Connection</dt><dd>${TYPE_NAME[type]}</dd></div>
        <div><dt>Readings</dt><dd>${esc(prevR)} to ${esc(currR)}</dd></div>
        <div><dt>Units used</dt><dd>${b.units}</dd></div>
      </dl>
      <table class="lines">
        ${rows}
        <tr class="sub"><td colspan="2">Energy charge</td><td class="n">${money(b.energy)}</td></tr>
        <tr><td colspan="2">Fixed charge</td><td class="n">${money(b.fixed)}</td></tr>
        <tr><td colspan="2">Electricity duty (${b.dutyPercent}%)</td><td class="n">${money(b.duty)}</td></tr>
      </table>
      <div class="total"><span>Total payable</span><strong>${money(b.total)}</strong></div>`;
  } catch (e) {
    msg.textContent = "Cannot reach the Java server. Start Server first.";
  }
}

function clearForm() {
  $("name").value = "";
  $("cid").value = "";
  document.querySelector('input[name="type"][value="domestic"]').checked = true;
  $("prev").value = 0;
  $("curr").value = 0;
  $("msg").textContent = "";
  $("bill").innerHTML = EMPTY_SLIP;
  updateUsed();
  renderTariff();
}

$("entry").addEventListener("submit", (e) => { e.preventDefault(); calculate(); });
$("reset").addEventListener("click", clearForm);
document.querySelectorAll('input[name="type"]').forEach((r) => r.addEventListener("change", renderTariff));
$("prev").addEventListener("input", updateUsed);
$("curr").addEventListener("input", updateUsed);
updateUsed();
renderTariff();
