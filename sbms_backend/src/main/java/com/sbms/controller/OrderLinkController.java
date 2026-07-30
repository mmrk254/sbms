package com.sbms.controller;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class OrderLinkController {

    @GetMapping(value = "/order", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> openOrderLink(@RequestParam(required = false) Long businessId,
                                                @RequestParam(required = false) Long productId) {
        String bId = businessId != null ? businessId.toString() : "";
        String pId = productId != null ? productId.toString() : "";
        String deepLink = "sbms://order?businessId=" + bId + "&productId=" + pId;
        String html = "<!doctype html><html><head><meta charset='utf-8'/>"
                + "<meta name='viewport' content='width=device-width, initial-scale=1'/>"
                + "<title>SBMS Order Portal</title>"
                + "<style>"
                + "body{font-family:Arial,sans-serif;background:#f5f7ff;margin:0;padding:16px;color:#1f2937;}"
                + ".wrap{max-width:760px;margin:0 auto;} .card{background:#fff;border-radius:14px;padding:16px;margin-bottom:14px;box-shadow:0 8px 20px rgba(0,0,0,.06);}"
                + "h2{margin:0 0 10px;} input,select,textarea,button{width:100%;padding:10px;margin:6px 0;border:1px solid #d1d5db;border-radius:10px;box-sizing:border-box;}"
                + "button{background:#2563eb;color:#fff;border:none;font-weight:600;cursor:pointer;} .secondary{background:#f3f4f6;color:#111827;}"
                + ".row{display:grid;grid-template-columns:1fr 1fr;gap:10px;} .muted{font-size:12px;color:#6b7280;} .ok{color:#065f46;} .warn{color:#92400e;}"
                + ".chip{display:inline-block;padding:4px 8px;border-radius:999px;background:#eef2ff;color:#3730a3;font-size:12px;margin-right:6px;}"
                + ".hide{display:none;} img{max-width:100%;border-radius:10px;}"
                + "</style></head><body><div class='wrap'>"
                + "<div class='card'><h2>Order Product</h2><p class='muted'>Works even without the app.</p>"
                + "<div id='productArea'>Loading product...</div></div>"
                + "<div class='card'><h2>Place Order</h2>"
                + "<input id='name' placeholder='Your full name'/>"
                + "<input id='phone' placeholder='Phone (e.g. 2547XXXXXXXX)'/>"
                + "<input id='qty' type='number' min='1' value='1' placeholder='Quantity'/>"
                + "<select id='delivery'><option value='DELIVERY'>Delivery</option><option value='PICKUP'>Pickup</option></select>"
                + "<textarea id='address' placeholder='Delivery address (required for delivery)'></textarea>"
                + "<select id='payment'><option value='Mpesa'>M-Pesa</option><option value='Cash'>Pay on delivery</option></select>"
                + "<button onclick='placeOrder()'>Place Order</button><div id='placeMsg' class='muted'></div></div>"
                + "<div class='card'><h2>Track Your Orders</h2>"
                + "<div class='row'><input id='trackPhone' placeholder='Phone used to order'/><button onclick='track()'>Track Progress</button></div>"
                + "<div id='trackList' class='muted'></div></div>"
                + "<div class='card'><h2>Product Reviews</h2><button onclick='loadReviews()'>Check Reviews</button><div id='reviewsBox' class='muted'></div></div>"
                + "<div class='card'><h2>More Options</h2>"
                + "<button class='secondary' onclick='browseMore()'>Browse more products</button>"
                + "<button class='secondary' onclick='alert(\"App install coming soon\")'>Install App (Coming Soon)</button>"
                + "<button class='secondary' onclick='submitFeedback()'>Give feedback on product</button>"
                + "<p class='muted'><a href='" + deepLink + "'>Open in SBMS App</a></p></div>"
                + "</div><script>"
                + "const businessId='" + bId + "'; const productId='" + pId + "'; let selectedProduct=null; let lastTracked=[];"
                + "function esc(s){return (s||'').toString().replace(/[&<>]/g,m=>({'&':'&amp;','<':'&lt;','>':'&gt;'}[m]));}"
                + "async function loadProduct(){ if(!businessId||!productId){document.getElementById('productArea').innerHTML='Missing product link parameters.'; return;}"
                + "const r=await fetch('/api/products/'+productId+'/business/'+businessId); if(!r.ok){document.getElementById('productArea').innerHTML='Product not found.';return;} const p=await r.json(); selectedProduct=p;"
                + "document.getElementById('productArea').innerHTML=`<h3>${esc(p.name||'Product')}</h3><p class='muted'>KSh ${p.price||0} | Stock: ${p.stock||0}</p>${p.imagePath?`<img src='${p.imagePath}'/>`:''}`; }"
                + "async function placeOrder(){ const msg=document.getElementById('placeMsg'); msg.className='muted';"
                + "const delivery=document.getElementById('delivery').value; const address=document.getElementById('address').value.trim();"
                + "if(delivery==='DELIVERY'&&!address){msg.className='warn';msg.textContent='Delivery address is required.';return;}"
                + "const body={businessId:Number(businessId),customerName:document.getElementById('name').value.trim(),customerPhone:document.getElementById('phone').value.trim(),deliveryType:delivery,deliveryAddress:address,paymentMethod:document.getElementById('payment').value,items:[{productId:Number(productId),quantity:Number(document.getElementById('qty').value||1)}]};"
                + "const r=await fetch('/api/orders',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify(body)}); if(!r.ok){msg.className='warn';msg.textContent='Could not place order. Check details and try again.'; return;} const order=await r.json();"
                + "msg.className='ok'; msg.textContent='Order placed. Order #'+order.id;"
                + "if(body.paymentMethod==='Mpesa'){ msg.textContent='Order placed. Sending M-Pesa prompt...'; await startMpesa(order.id, body.customerPhone, body.customerName, Number(document.getElementById('qty').value||1)); }}"
                + "async function startMpesa(orderId, phone, customer, qty){ const msg=document.getElementById('placeMsg');"
                + "const total=Math.ceil((selectedProduct&&selectedProduct.price?Number(selectedProduct.price):0)*qty);"
                + "const stk={businessId:Number(businessId),orderId:Number(orderId),phone:phone,amount:total,accountRef:selectedProduct&&selectedProduct.name?selectedProduct.name:'Order',description:'Order #'+orderId};"
                + "const r=await fetch('/payments/mpesa/stk-push',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify(stk)});"
                + "if(!r.ok){msg.className='warn';msg.textContent='M-Pesa initiated but payment verification may delay. Use Track Progress.'; return;} const j=await r.json(); const id=j.checkoutRequestId;"
                + "if(!id){msg.className='warn';msg.textContent='Payment request sent. Track progress in a moment.';return;} msg.className='ok'; msg.textContent='M-Pesa prompt sent. Waiting for confirmation...';"
                + "const started=Date.now(); while(Date.now()-started<180000){ await new Promise(x=>setTimeout(x,2500)); const qs=await fetch('/payments/mpesa/stk-status?checkoutRequestId='+encodeURIComponent(id)); if(!qs.ok) continue; const st=await qs.json();"
                + "if((st.status||'').toUpperCase()==='SUCCESS'){msg.className='ok'; msg.textContent='Payment confirmed successfully.'; return;}"
                + "if(['FAILED','CANCELLED','TIMEOUT','INSUFFICIENT_BALANCE'].includes((st.status||'').toUpperCase())){msg.className='warn'; msg.textContent='Payment is still processing or needs attention. Use Track Progress.'; return;}}"
                + "msg.className='warn'; msg.textContent='Payment verification still in progress. Use Track Progress.'; }"
                + "async function track(){ const phone=document.getElementById('trackPhone').value.trim(); const box=document.getElementById('trackList'); if(!phone){box.textContent='Enter phone number.';return;}"
                + "const r=await fetch('/api/orders/track?businessId='+encodeURIComponent(businessId)+'&customerPhone='+encodeURIComponent(phone)); if(!r.ok){box.textContent='Could not load tracking right now.';return;} const arr=await r.json(); lastTracked=arr||[];"
                + "if(!arr.length){box.textContent='No orders found for this phone.';return;} box.innerHTML=arr.map(o=>`<div class='card' style='margin:8px 0'><div><span class='chip'>#${o.id}</span><span class='chip'>${esc(o.orderStatus||'')}</span><span class='chip'>Payment: ${esc(o.paymentStatus||'')}</span></div><div class='muted'>Delivery: ${esc(o.deliveryType||'')} ${o.deliveryAddress?(' | '+esc(o.deliveryAddress)):''}</div><div class='muted'>Reference: ${esc(o.referenceNumber||'-')}</div>${o.orderStatus==='COMPLETED'&&!o.customerConfirmedReceived?`<button onclick='confirmReceived(${o.id})'>Confirm Delivered / Picked Up</button>`:''}</div>`).join(''); }"
                + "async function confirmReceived(id){ await fetch('/api/orders/'+id+'/customer/confirm-received',{method:'PUT'}); track(); }"
                + "async function loadReviews(){ const box=document.getElementById('reviewsBox'); box.textContent='Loading...';"
                + "const r=await fetch('/api/orders/business/'+encodeURIComponent(businessId)); if(!r.ok){box.textContent='Could not load reviews';return;} const arr=await r.json();"
                + "const reviews=(arr||[]).filter(o=>o.feedbackText&&o.items&&o.items.some(it=>String(it.productId)===String(productId)));"
                + "if(!reviews.length){box.textContent='No reviews yet for this product.';return;}"
                + "box.innerHTML=reviews.map(o=>`<div style='margin:8px 0;padding:8px;background:#f8fafc;border-radius:8px'><b>${esc(o.customerName||'Customer')}</b><div>${esc(o.feedbackText||'')}</div></div>`).join(''); }"
                + "function browseMore(){ location.href='/shop?businessId='+encodeURIComponent(businessId); }"
                + "async function submitFeedback(){ if(!lastTracked.length){alert('Track an order first'); return;} const o=lastTracked[0]; const text=prompt('Share your feedback for order #'+o.id); if(!text) return;"
                + "await fetch('/api/orders/'+o.id+'/feedback',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({feedbackText:text})}); alert('Feedback received. Thank you!'); }"
                + "document.getElementById('delivery').addEventListener('change',e=>{document.getElementById('address').style.display=e.target.value==='DELIVERY'?'block':'none';});"
                + "loadProduct();"
                + "</script></body></html>";

        return ResponseEntity.ok(html);
    }

    @GetMapping(value = "/shop", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> shop(@RequestParam(required = false) Long businessId) {
        String bId = businessId != null ? businessId.toString() : "";
        String html = "<!doctype html><html><head><meta charset='utf-8'/>"
                + "<meta name='viewport' content='width=device-width, initial-scale=1'/>"
                + "<title>SBMS Product Catalog</title>"
                + "<style>body{font-family:Arial,sans-serif;background:#f5f7ff;margin:0;padding:14px;} .wrap{max-width:900px;margin:0 auto;} .grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(220px,1fr));gap:12px;} .card{background:#fff;border-radius:12px;padding:12px;box-shadow:0 8px 18px rgba(0,0,0,.06);} img{width:100%;height:140px;object-fit:cover;border-radius:8px;} a.btn{display:inline-block;margin-top:8px;padding:8px 10px;background:#2563eb;color:#fff;text-decoration:none;border-radius:8px;font-size:13px;}</style>"
                + "</head><body><div class='wrap'><h2>Browse Products</h2><div id='grid' class='grid'></div></div>"
                + "<script>const businessId='" + bId + "'; async function load(){const r=await fetch('/api/products/business/'+encodeURIComponent(businessId)); if(!r.ok){document.getElementById('grid').innerHTML='Failed to load products';return;} const arr=await r.json();"
                + "document.getElementById('grid').innerHTML=(arr||[]).map(p=>`<div class='card'>${p.imagePath?`<img src='${p.imagePath}'/>`:''}<h4>${(p.name||'Product')}</h4><div>KSh ${p.price||0}</div><div>Stock: ${p.stock||0}</div><a class='btn' href='/order?businessId=${businessId}&productId=${p.id}'>Order this product</a></div>`).join('');}"
                + "load();</script></body></html>";
        return ResponseEntity.ok(html);
    }
}

