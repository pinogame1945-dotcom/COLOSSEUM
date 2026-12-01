package com.colosseum.arena;
import org.json.JSONObject;

/** User-selected artifact acquisition only; no service API assumptions or native JS bridge. */
final class ArtifactScripts {
 static String js(int tab,String page,String key,String op,String url,String name,String mime,int index,long offset){
  return "(()=>{const tab="+tab+",page="+JSONObject.quote(page)+",key="+JSONObject.quote(key)+",op="+JSONObject.quote(op)+",url="+JSONObject.quote(url)+",name="+JSONObject.quote(name)+",mime="+JSONObject.quote(mime)+",idx="+index+",offset="+offset+";"+"""
   if(location.href!==page||location.protocol!=='https:')return {status:'page_changed'};
   const visible=e=>e&&e.isConnected&&e.getClientRects().length>0&&getComputedStyle(e).visibility!=='hidden';
   const list=(root,q)=>Array.from(root.querySelectorAll(q)).filter(visible);
   const norm=s=>String(s||'').trim();
   const scheme=s=>{try{return new URL(s,location.href).protocol.slice(0,-1);}catch(e){return 'unknown';}};
   const start=(href,fileName,fileType)=>{
    const protocol=scheme(href);
    if(!['https','blob','data'].includes(protocol))return {status:'unsupported_scheme',scheme:protocol};
    const state={phase:'fetching',name:fileName||'',mime:fileType||'',blob:null,chunk:null,reading:false};
    window[key]=state;
    (async()=>{
     try{
      const response=await fetch(href,{credentials:'same-origin',referrerPolicy:'no-referrer'});
      if(!response.ok){state.phase='http_error';state.code=response.status;return;}
      const disposition=response.headers.get('content-disposition')||'';
      const utf=disposition.match(/filename\\*\\s*=\\s*UTF-8''([^;]+)/i);
      const plain=disposition.match(/filename\\s*=\\s*(?:"([^"]+)"|([^;]+))/i);
      if(utf){try{state.name=decodeURIComponent(utf[1].trim());}catch(e){}}
      else if(plain)state.name=norm(plain[1]||plain[2]);
      if(!state.name&&protocol==='https'){try{state.name=decodeURIComponent(new URL(response.url||href).pathname.split('/').pop()||'');}catch(e){}}
      state.mime=(response.headers.get('content-type')||state.mime||'application/octet-stream').split(';')[0].trim();
      if(state.mime.toLowerCase()==='text/html'&&!/\\.html?$/i.test(state.name)){state.phase='html_response';return;}
      state.blob=await response.blob();state.phase='ready';
     }catch(e){state.phase='fetch_failed';}
    })();
    return {status:'fetch_started',scheme:protocol};
   };
   if(op==='clear'){delete window[key];return {status:'cleared'};}
   if(op==='scan'){
    let roots=[];
    if(tab===0){
     const turns=list(document,'[data-virtualized-turn]');
     if(turns.length){const last=turns[turns.length-1];roots=list(last,'[data-response-body]');if(!roots.length)roots=list(last,'[data-message-author-role="assistant"]');}
    }else{
     const logs=list(document,'[role="log"]');
     if(logs.length===1){const items=list(logs[0],'[data-message-item][data-message-role]'),last=items[items.length-1];
      if(last?.getAttribute('data-message-role')==='assistant'){
       const turn=last.getAttribute('data-message-turn-id');roots=[last];
       if(turn)for(let i=items.length-2;i>=0;i--){const item=items[i];if(item.getAttribute('data-message-role')!=='assistant'||item.getAttribute('data-message-turn-id')!==turn)break;roots.unshift(item);}
      }
     }
    }
    const candidates=[...new Set(roots.flatMap(e=>list(e,'a[href]')))].flatMap(a=>{
     const href=a.getAttribute('href')||'',protocol=scheme(href),label=norm(a.innerText||a.getAttribute('aria-label')||a.getAttribute('title')||'');
     const download=a.hasAttribute('download'),filename=norm(a.getAttribute('download')||'');
     const fileHint=/\\.[a-z0-9]{1,12}(?:$|[?#\\s])/i.test(label)||/\\.(?:csv|txt|pdf|docx?|xlsx?|pptx?|zip|json|png|jpe?g|webp|md|html?|xml|tsv|log|py|js|apk)(?:$|[?#])/i.test(href);
     if(!['https','sandbox','blob','data'].includes(protocol)||!(download||protocol!=='https'||fileHint||/download|ダウンロード|保存/i.test(label)))return [];
     return [{a,href,label:label||filename||'download',filename,protocol,download}];
    });
    window[key]={phase:'scanned',candidates};
    return {status:'scanned',links:candidates.map((c,i)=>({index:i,label:c.label.slice(0,160),scheme:c.protocol,download:c.download}))};
   }
   if(op==='choose'){
    const entry=window[key]?.candidates?.[idx];
    if(!entry||!visible(entry.a)||entry.a.getAttribute('href')!==entry.href)return {status:'link_changed'};
    // Sandbox URLs are UI handles; let the provider resolve them via its own link handler.
    if(entry.protocol==='sandbox'||entry.download&&entry.protocol==='https'){
     window[key]={phase:'awaiting_download'};
     entry.a.click();return {status:'clicked',scheme:entry.protocol};
    }
    const href=new URL(entry.href,location.href).href;
    return start(href,entry.filename||(/\\.[a-z0-9]{1,12}$/i.test(entry.label)?entry.label:''),'');
   }
   if(op==='event')return start(url,name,mime);
   const state=window[key];
   if(!state)return {status:'capture_missing'};
   if(op==='status'){
    return {status:state.phase,code:state.code||0,name:state.name||'',mime:state.mime||'',size:state.blob?.size??-1};
   }
   if(op==='chunk'){
    if(state.phase!=='ready'||!state.blob)return {status:'not_ready'};
    if(offset<0||offset>state.blob.size)return {status:'invalid_offset'};
    if(offset===state.blob.size)return {status:'eof',offset};
    if(state.chunk?.offset===offset)return {status:'chunk',offset,data:state.chunk.data,count:state.chunk.count};
    if(state.reading)return {status:'reading'};
    state.chunk=null;state.reading=true;
    const part=state.blob.slice(offset,offset+128*1024),reader=new FileReader();
    reader.onload=()=>{state.chunk={offset,data:String(reader.result).split(',')[1]||'',count:part.size};state.reading=false;};
    reader.onerror=()=>{state.phase='read_failed';state.reading=false;};
    reader.readAsDataURL(part);return {status:'reading'};
   }
   return {status:'unknown_op'};
   """+"})()";
 }
}
