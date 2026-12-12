const api = (window.API_BASE || "").replace(/\/$/, "");
const demo = !api;
const items = [
  {sku:"BAG-01", name:"Everyday Tote", icon:"👜", stock:10},
  {sku:"SHOE-01", name:"Classic Sneakers", icon:"👟", stock:6},
  {sku:"WATCH-01", name:"Minimal Watch", icon:"⌚", stock:4}
];
document.getElementById("mode").textContent = demo ? "Offline preview — simulated stock (not connected to AWS)" : "Live AWS API";
const message = document.getElementById("message");
const outstanding = new Map();
function showStatus(text){message.textContent=text;}
async function call(path, opts={}) {
  const response = await fetch(api + path, opts);
  if (!response.ok) throw new Error("API response " + response.status);
  return response.json();
}
function displayStock(item){
  const el = document.getElementById(item.sku+"-stock");
  el.textContent = item.stock === null ? "Stock unavailable" : item.stock+" available";
  document.getElementById(item.sku+"-buy").disabled = item.stock === null || item.stock === 0;
}
async function refresh(item) {
  if(!demo) {
    try { const result = await call("/inventory/"+item.sku); item.stock=result.stock; }
    catch { item.stock=null; }
  }
  displayStock(item);
}
async function place(item, qty){
  if(!Number.isInteger(qty)||qty<1||qty>10){showStatus("Enter a quantity between 1 and 10.");return;}
  const button = document.getElementById(item.sku+"-buy");
  button.disabled = true;
  let id = outstanding.get(item.sku+":"+qty) || ("order-"+crypto.randomUUID());
  outstanding.set(item.sku+":"+qty,id);
  const payload = {orderId:id,sku:item.sku,quantity:qty};
  try {
    showStatus("Submitting "+id+"…");
    if(demo){
      await new Promise(resolve=>setTimeout(resolve,500));
      const confirmed = item.stock>=qty;
      if(confirmed)item.stock-=qty;
      showStatus((confirmed?"CONFIRMED":"REJECTED — insufficient stock")+" (offline simulation). Order: "+id);
      outstanding.delete(item.sku+":"+qty);
      return;
    }
    const result=await call("/orders",{method:"POST",headers:{"Content-Type":"application/json"},body:JSON.stringify(payload)});
    showStatus(result.status+" — "+id);
    for(let i=0;i<20;i++){
      await new Promise(resolve=>setTimeout(resolve,1000));
      const order=await call("/orders/"+id);
      showStatus(order.status+" — "+id);
      if(order.status!=="PENDING"){outstanding.delete(item.sku+":"+qty);return;}
    }
    showStatus("Still pending. Retry the same item and quantity to check this order: "+id);
  }catch(error){
    showStatus(error.message+". Retry the same item and quantity to safely reuse order ID "+id+".");
  }finally{ await refresh(item); }
}
for(const item of items){
  const card=document.createElement("article");
  card.className="product";
  card.innerHTML='<div class="art"></div><h2></h2><div class="sku"></div><p class="stock"></p><div class="controls"><input type="number" min="1" max="10" value="1" aria-label="Quantity"><button>Place order</button></div>';
  card.querySelector(".art").textContent=item.icon;
  card.querySelector("h2").textContent=item.name;
  card.querySelector(".sku").textContent=item.sku;
  card.querySelector(".stock").id=item.sku+"-stock";
  card.querySelector("button").id=item.sku+"-buy";
  card.querySelector("button").addEventListener("click",()=>place(item,Number(card.querySelector("input").value)));
  document.getElementById("products").appendChild(card);
  refresh(item);
}
