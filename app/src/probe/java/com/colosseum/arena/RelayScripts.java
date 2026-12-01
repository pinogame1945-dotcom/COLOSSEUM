package com.colosseum.arena;
import org.json.JSONObject;

/** Approved relay scripts; autoRead is used only in an explicitly started bounded live test. */
final class RelayScripts {
 /** Same conservative readiness predicate used at preview polling and the final send click. */
 static String imageGateFunction(){
  return """
   const imageGate=(root,tab)=>{
    if(!root)return {imageState:'no_composer',imageCount:0};
    const shown=e=>e.isConnected&&e.getClientRects().length>0&&getComputedStyle(e).visibility!=='hidden';
    const imgs=[...root.querySelectorAll('img')].filter(shown);
    const n=imgs.length;
    const rootFlags=[...root.querySelectorAll('progress,[role=progressbar],[aria-busy=true],[role=alert]')].filter(shown);
    const pageFlags=[...document.querySelectorAll('progress,[role=progressbar],[aria-busy=true]')].filter(shown);
    const diag={imageCount:n,rootBlocked:rootFlags.length,rootAlerts:rootFlags.filter(e=>e.getAttribute('role')==='alert').length,pageBlocked:pageFlags.length};
    if(rootFlags.length||pageFlags.length)return {imageState:'busy_or_alert',...diag};
    if(n===0)return {imageState:'empty',...diag};
    if(n!==1)return {imageState:'ambiguous',...diag};
    const e=imgs[0],src=e.getAttribute('src')||'';
    const kind=src.startsWith('data:')?'data':src.startsWith('blob:')?'blob':'other';
    const rect=e.getBoundingClientRect();
    if((kind!=='data'&&kind!=='blob')||!e.complete||e.naturalWidth<=0||rect.width<24||rect.height<24)return {imageState:'not_ready',...diag,previewKind:kind,previewLoaded:!!e.complete,previewWidth:Math.round(rect.width),previewHeight:Math.round(rect.height)};
    return {imageState:'preview_ready',...diag,previewKind:kind,previewLoaded:!!e.complete,previewWidth:Math.round(rect.width),previewHeight:Math.round(rect.height)};
   };
  """;
 }
 private static String origin(int tab){
  return tab==0?"(location.hostname==='chatgpt.com'||location.hostname==='www.chatgpt.com')":"(location.hostname==='muse.ai'||location.hostname.endsWith('.muse.ai'))";
 }
 private static String prelude(int tab){
  return "(()=>{if(location.protocol!=='https:'||location.port&&location.port!=='443'||!"+origin(tab)+")return {status:'origin'};"+"""
   const visible=e=>e&&e.isConnected&&e.getClientRects().length>0&&getComputedStyle(e).visibility!=='hidden';
   const usable=e=>visible(e)&&!e.disabled&&!e.readOnly&&e.getAttribute('aria-disabled')!=='true';
   const list=(root,s)=>Array.from(root.querySelectorAll(s)).filter(visible);
   const label=e=>(e.getAttribute('aria-label')||e.getAttribute('title')||'').trim();
   const stopping=e=>/^(stop|stop generating|stop generation|stop response|停止|回答を停止|生成を停止)$/i.test(label(e))||['stop-button','stop-generating-button'].includes(e.getAttribute('data-testid'));
   const norm=s=>String(s||'').replace(/\\r\\n/g,'\\n').trim();
   // ProseMirror renders adjacent paragraphs with extra layout newlines in innerText.
   // Reconstruct only plain paragraph/div trees, preserving empty paragraphs and hard breaks.
   const editorNorm=s=>norm(s).replace(/\\u00a0/g,' ');
   // A visible user bubble is local DOM evidence, not delivery confirmation.
   const museDeliveryProblem=()=>{
    const logs=list(document,'[role="log"]');
    if(logs.length!==1||getComputedStyle(logs[0]).flexDirection==='column-reverse')return null;
    const items=list(logs[0],'[data-message-item][data-message-role]');
    const last=items[items.length-1];
    if(!last||last.getAttribute('data-message-role')!=='user')return null;
    const marker=last.getAttribute('data-message-id')||'';
    if(!marker)return null;
    const failed=list(last,'span.text-text-destructive').some(e=>norm(e.innerText).replace(/\\s+/g,'').includes('配信が確認されていません'));
    return failed?{status:'delivery_unconfirmed',reason:'muse_delivery_unconfirmed',marker,userId:marker,lastRole:'user',turns:items.length}:null;
   };
   const blockText=el=>{
    const nodes=Array.from(el.childNodes||[]);
    const block=n=>n.nodeType===1&&['P','DIV'].includes(n.tagName);
    if(!nodes.length||!nodes.every(block))return null;
    const inline=n=>{
     if(n.nodeType===3)return n.nodeValue||'';
     if(n.nodeType!==1)return null;
     if(n.tagName==='BR')return n.classList?.contains('ProseMirror-trailingBreak')?'':'\\n';
     if(!['SPAN','B','STRONG','I','EM','U','S','CODE','A'].includes(n.tagName))return null;
     const parts=Array.from(n.childNodes||[]).map(inline);
     return parts.some(x=>x===null)?null:parts.join('');
    };
    const emptyPlaceholder=n=>n.nodeType===3?!(n.nodeValue||''):n.nodeType===1&&(n.tagName==='BR'||n.tagName==='SPAN'&&Array.from(n.childNodes||[]).every(emptyPlaceholder));
    const readBlock=n=>{
     const children=Array.from(n.childNodes||[]);
     // An explicitly empty paragraph contains no user text. Its BR is a
     // layout placeholder; the paragraph boundary itself is retained.
     if(n.tagName==='P'&&n.hasAttribute?.('data-empty-paragraph')&&children.every(emptyPlaceholder))return '';
     const nested=children.some(block);
     if(nested&&!children.every(block))return null;
     const parts=children.map(nested?readBlock:inline);
     return parts.some(x=>x===null)?null:parts.join(nested?'\\n':'');
    };
    const blocks=nodes.map(readBlock);
    return blocks.some(x=>x===null)?null:blocks.join('\\n');
   };
   const draftSnapshot=el=>({raw:norm(el.innerText),structural:blockText(el)});
   const draftShape=el=>{
    let empty=0,breaks=0,placeholder=0;const unknown=new Set();
    const walk=n=>{if(n.nodeType!==1)return;
     if(n.hasAttribute?.('data-empty-paragraph'))empty++;
     if(n.tagName==='BR'){breaks++;if(n.classList?.contains('ProseMirror-trailingBreak'))placeholder++;}
     if(!['P','DIV','SPAN','B','STRONG','I','EM','U','S','CODE','A','BR'].includes(n.tagName))unknown.add(n.tagName);
     Array.from(n.childNodes||[]).forEach(walk);
    };
    Array.from(el.childNodes||[]).forEach(walk);
    return 'empty='+empty+',br='+breaks+',trailing='+placeholder+',unknown='+Array.from(unknown).slice(0,12).join(',');
   };
   const bindDraft=(token,el)=>{
    const previous=window.__colosseumOwnedDraft;
    if(previous?.invalidate){previous.el.removeEventListener?.('beforeinput',previous.invalidate);previous.el.removeEventListener?.('input',previous.invalidate);}
    const p={token,el,valid:true,clearing:false,mutating:false,humanEdited:false};window.__colosseumOwnedDraft=p;
    const invalidate=e=>{if(p.mutating||e?.isTrusted===false)return;p.valid=false;p.humanEdited=true;};
    p.invalidate=invalidate;
    el.addEventListener('beforeinput',invalidate);
    el.addEventListener('input',invalidate);
    return p;
   };
   const inspectDraft=(el,body)=>{
    const raw=norm(el.isContentEditable?el.innerText:el.value),expected=norm(body);
    const structural=el.isContentEditable?blockText(el):null;
    const eq=s=>s!==null&&(norm(s)===expected||(el.isContentEditable&&editorNorm(s)===editorNorm(expected)));
    const match=eq(raw)?'display':eq(structural)?'paragraphs':'none';
    const countLines=s=>s===null?-1:(s.match(/\\n/g)||[]).length;
    let at=0;while(at<raw.length&&at<expected.length&&raw[at]===expected[at])at++;
    return {match,expected:expected.length,actual:raw.length,structural:structural===null?-1:norm(structural).length,expectedLines:countLines(expected),actualLines:countLines(raw),structuralLines:countLines(structural),diffAt:at,shape:el.isContentEditable?draftShape(el):''};
   };
   const scopes=list(document,"""+(tab==0?"'[data-thread-scroll-footer]'":"'[data-hatch-composer-root]'")+"""
   );
   const editorSelector="""+(tab==0?"'[data-composer-markdown][role=\"textbox\"][contenteditable=\"true\"], [data-composer-input] [role=\"textbox\"][contenteditable=\"true\"]'":"'textarea,[role=\"textbox\"][contenteditable=\"true\"]'")+"""
   ;
   const matching=scopes.filter(e=>list(e,editorSelector).some(usable));
   let scope=matching.length===1?matching[0]:matching.length===0&&scopes.length===1?scopes[0]:null;
   let scopeSource=scope?'thread':'missing';
   // On the GPT home screen the composer can be outside the thread footer.
   // Only accept a unique composer/form with its own explicit trailing controls.
   if(location.hostname==='chatgpt.com'||location.hostname==='www.chatgpt.com'){
    if(!matching.length&&location.pathname==='/'&&!list(document,'[data-virtualized-turn],[data-response-body],[data-message-author-role]').length){
     const homeEditors=list(document,editorSelector).filter(usable);
     if(homeEditors.length===1){
      const e=homeEditors[0];
      const parents=[e.closest('[data-composer-body]'),e.closest('form'),e.closest('[data-composer-root]')].filter((x,i,a)=>x&&a.indexOf(x)===i&&visible(x));
      const valid=parents.filter(x=>list(x,editorSelector).filter(usable).length===1&&list(x,'[data-composer-trailing-controls]').length===1);
      if(valid.length&&valid.every(x=>x===valid[0]||x.contains(valid[0])||valid[0].contains(x))){
       scope=valid.find(x=>valid.every(y=>y===x||y.contains(x)))||null;
       scopeSource=scope?'home_composer':'missing';
      }
     }
    }
   }
   const scopeCount=scopes.length,matchingCount=matching.length;
   const busy=()=>Boolean(scope&&list(scope,'button').some(stopping));
   """;
 }
 /** Explicitly selected original bytes, transferred in chunks to both approved pages. */
 static String fileGateFunction(){
  return """
   const fileGate=(root,tab,name,image)=>{
    const g=imageGate(root,tab);
    if(image)return g;
    if(!root)return g;
    // Diagnostic / manual preview only; direct delivery does not wait on this.
    const expected=String(name||'').normalize('NFC').trim();
    const seen=!!expected&&[...root.querySelectorAll('[title],[aria-label],span,div,p')].some(e=>{
     if(!visible(e)||e.closest('[contenteditable=true],textarea')||e.querySelector?.('[contenteditable=true],textarea,input[type=file]'))return false;
     return [e.getAttribute('title'),e.getAttribute('aria-label'),e.textContent,e.innerText].some(v=>String(v||'').normalize('NFC').trim()===expected);
    });
    return {...g,filenameMatched:seen,fileMatch:seen?'exact':'none',imageState:g.imageState==='busy_or_alert'?g.imageState:seen?'preview_ready':g.imageState==='empty'?'empty':'ambiguous'};
   };
  """;
 }
 static String directFile(int tab,String url,String key,String name,String mime,String chunk,String op,long size){
  if(tab!=0&&tab!=1)throw new IllegalArgumentException("file target");
  return prelude(tab)+imageGateFunction()+fileGateFunction()+"const tab="+tab+", expected="+JSONObject.quote(url)+", key="+JSONObject.quote(key)+", name="+JSONObject.quote(name)+", mime="+JSONObject.quote(mime)+", op="+JSONObject.quote(op)+", chunk="+JSONObject.quote(chunk)+", size="+size+";"+"""
   if(location.href!==expected)return {status:'thread_changed'};
   if(op==='clear'){delete window[key];return {status:'cleared'};}
   if(op==='chunk'){
    const state=window[key];if(!state||state.url!==expected)return {status:'transfer_missing'};
    try{const raw=atob(chunk),bytes=new Uint8Array(raw.length);for(let i=0;i<raw.length;i++)bytes[i]=raw.charCodeAt(i);state.parts.push(bytes);state.size+=bytes.length;return {status:'chunk_ok',size:state.size};}catch(e){return {status:'chunk_failed'};}
   }
   if(op==='preview'){
    const generating=busy();
    if(!scope||generating)return {status:'composer_unavailable',composerPresent:!!scope,composerBusy:generating};
    return {status:'ok',composerPresent:true,composerBusy:false,...fileGate(scope,tab,name,mime.toLowerCase().startsWith('image/'))};
   }
   if(!scope||busy())return {status:'composer_unavailable'};
   const editors=list(scope,editorSelector).filter(usable);
   if(editors.length!==1)return {status:'editor_ambiguous'};
   if(norm(editors[0].isContentEditable?editors[0].innerText:editors[0].value))return {status:'draft_exists'};
   if(imageGate(scope,tab).imageState!=='empty'||fileGate(scope,tab,name,false).imageState!=='empty')return {status:'attachment_not_empty'};
   const inputs=[...document.querySelectorAll('input[type=file]')];
   if(inputs.some(e=>e.files&&e.files.length))return {status:'existing_selection'};
   let choices=[];
   if(tab===0){
    const forms=[...new Set(inputs.map(e=>e.closest('form')).filter(Boolean))];
    if(forms.length!==1||!forms[0].contains(editors[0]))return {status:'form_ambiguous'};
    choices=inputs.filter(e=>e.closest('form')===forms[0]&&!e.disabled&&e.getAttribute('aria-disabled')!=='true'&&e.multiple&&!e.accept.trim());
   }else{
    if(inputs.length!==1)return {status:'input_ambiguous'};
    choices=inputs.filter(e=>!e.disabled&&e.getAttribute('aria-disabled')!=='true'&&e.multiple&&!e.accept.trim());
   }
   if(choices.length!==1||!choices[0].isConnected)return {status:'input_ambiguous'};
   if(typeof File!=='function'||typeof DataTransfer!=='function')return {status:'api_unavailable'};
   if(op==='init'){if(window[key])return {status:'transfer_exists'};window[key]={url:expected,parts:[],size:0};return {status:'direct_ready',composerPresent:true,scopeSource,...fileGate(scope,tab,name,mime.toLowerCase().startsWith('image/'))};}
   if(op!=='deliver')return {status:'unknown_op'};
   const state=window[key];if(!state||state.url!==expected||state.size!==size)return {status:'size_mismatch'};
   try{
    const file=new File(state.parts,name,{type:mime});delete window[key];
    const dt=new DataTransfer();dt.items.add(file);
    const input=choices[0];input.files=dt.files;
    if(input.files.length!==1||input.files[0].size!==size||input.files[0].name!==name)return {status:'assignment_failed'};
    input.dispatchEvent(new Event('change',{bubbles:true}));
    return {status:'direct_dispatched'};
   }catch(e){delete window[key];return {status:'direct_rejected'};}
   """+"})()";
 }
 static String read(int tab,boolean selectedOnly){if(tab==5)return ClaudeScripts.read();if(tab==4)return DeepSeekScripts.read();if(tab==3)return GrokScripts.read();return readMode(tab,selectedOnly,false);}
 static String autoRead(int tab){if(tab==5)return ClaudeScripts.read();if(tab==4)return DeepSeekScripts.read();if(tab==3)return GrokScripts.read();return readMode(tab,false,true);}
 /** Read-only diagnostics. Never authorizes a response. */
 static String museBackgroundProbe(){
  return prelude(1)+"""
   const raw=(root,selector)=>Array.from(root.querySelectorAll(selector));
   const key=e=>String(e||'').slice(0,160);
   const fingerprint=s=>{let a=2166136261,b=5381;for(let i=0;i<s.length;i++){const c=s.charCodeAt(i);a=Math.imul(a^c,16777619);b=Math.imul(b,33)^c;}return (a>>>0).toString(16)+':'+(b>>>0).toString(16);};
   const rowsSelector='[data-message-item][data-message-role]';
   const bodySelector='[data-hatch-assistant-message-body]';
   const flagSelector='[data-hatch-markdown-streaming="true"],[aria-busy="true"]';
   const summarize=(logs,query)=>{
    const d={logs:logs.length,turns:-1,lastRole:'unknown',answerId:'',userId:'',chars:0,renderedChars:0,bodies:0,busy:0,streaming:0,artifacts:0,order:'unknown'};
    if(logs.length!==1)return d;
    const log=logs[0],rows=query(log,rowsSelector);
    d.order=getComputedStyle(log).flexDirection||'unknown';d.turns=rows.length;
    if(!rows.length)return d;
    const last=rows[rows.length-1],role=e=>e.getAttribute('data-message-role');
    d.lastRole=role(last)||'unknown';
    if(d.lastRole!=='assistant'){
     if(d.lastRole==='user')d.userId=key(last.getAttribute('data-message-id'));
     return d;
    }
    const turnId=last.getAttribute('data-message-turn-id')||'';
    const group=[last];
    if(turnId)for(let i=rows.length-2;i>=0;i--){
     if(role(rows[i])!=='assistant'||rows[i].getAttribute('data-message-turn-id')!==turnId)break;
     group.unshift(rows[i]);
    }
    d.answerId=key(turnId?'muse-turn:'+turnId:last.getAttribute('data-message-id'));
    const previous=rows.slice(0,rows.length-group.length).reverse().find(e=>role(e)==='user');
    d.userId=key(previous?.getAttribute('data-message-id'));
    const bodies=[...new Set(group.flatMap(e=>query(e,bodySelector)))];
    d.bodies=bodies.length;
    const bodyText=norm(bodies.map(e=>e.textContent||'').join('\\n\\n'));
    d.chars=bodyText.length;d.bodyFingerprint=fingerprint(bodyText);
    d.renderedChars=norm(bodies.map(e=>e.innerText||'').join('\\n\\n')).length;
    d.busy=group.filter(e=>e.getAttribute('aria-busy')==='true').length+[...new Set(group.flatMap(e=>query(e,'[aria-busy="true"]')))].length;
    d.streaming=[...new Set(group.flatMap(e=>query(e,'[data-hatch-markdown-streaming="true"]')))].length;
    d.blocked=group.some(e=>e.getAttribute('aria-busy')==='true'||query(e,flagSelector).length>0);
    d.artifacts=[...new Set(group.flatMap(e=>query(e,'[data-testid="hatch-chat-attachment-presentation-file"]')))].length;
    return d;
   };
   const rawScopes=raw(document,'[data-hatch-composer-root]');
   const rawStops=[...new Set(rawScopes.flatMap(e=>raw(e,'button').filter(stopping)))];
   return {status:'ok',visibility:document.visibilityState||'unknown',focus:typeof document.hasFocus==='function'&&document.hasFocus(),ready:document.readyState||'unknown',rawScopes:rawScopes.length,visibleScopes:scopeCount,scope:!!scope,rawStops:rawStops.length,visibleStops:scope?list(scope,'button').filter(stopping).length:0,composerBusy:busy(),raw:summarize(raw(document,'[role="log"]'),raw),visible:summarize(list(document,'[role="log"]'),list)};
  """+"})()";
 }
 static String autoReadWithMuseProbe(){
  return "(()=>{const result="+autoRead(1)+";try{result.museDiag="+museBackgroundProbe()+";}catch(e){result.museDiag={status:'probe_error'};}return result;})()";
 }
 /** Read-only GPT diagnostic; raw and visible tail are compared independently. */
 static String gptBackgroundProbe(){
  return prelude(0)+"""
   const raw=(root,s)=>Array.from(root.querySelectorAll(s));
   const summarize=query=>{
    const turns=query(document,'[data-virtualized-turn]'),last=turns[turns.length-1];
    const d={turns:turns.length,userId:'',bodies:0,chars:0,renderedChars:0,lastRole:'unknown',turnState:'unknown'};
    if(!last)return d;
    const marker=last.querySelector('[data-turn-key]');
    d.userId=String(last.getAttribute('data-turn-key')||marker?.getAttribute('data-turn-key')||'').slice(0,160);
    const roots=query(last,'[data-response-body]');
    const fallback=roots.length?roots:query(last,'[data-message-author-role="assistant"]');
    const bodies=fallback.filter(e=>!fallback.some(other=>other!==e&&other.contains?.(e)));
    const bodyText=norm(bodies.map(e=>e.textContent||'').join('\\n'));
    d.bodies=bodies.length;d.chars=bodyText.length;
    let h=2166136261,k=5381;for(let i=0;i<bodyText.length;i++){const c=bodyText.charCodeAt(i);h=Math.imul(h^c,16777619);k=Math.imul(k,33)^c;}
    d.bodyFingerprint=(h>>>0).toString(16)+':'+(k>>>0).toString(16);
    d.answerId=String(bodies.map(e=>e.getAttribute('data-message-id')||e.getAttribute('data-chatgpt-selection-message-id')||'').join('|')).slice(0,160);
    d.renderedChars=norm(bodies.map(e=>e.innerText||'').join('\\n')).length;
    const users=query(last,'[data-search-result-target]').filter(e=>!e.closest('[data-response-body]'));
    d.lastRole=bodies.length?'assistant':users.length===1?'user':'unknown';
    d.turnState=last.querySelector('[data-talvt-turn-state]')?.getAttribute('data-talvt-turn-state')||'unknown';
    return d;
   };
   return {status:'ok',visibility:document.visibilityState||'unknown',ready:document.readyState||'unknown',composerBusy:busy(),scope:!!scope,raw:summarize(raw),visible:summarize(list)};
  """+"})()";
 }
 static String autoReadWithBackgroundProbe(int tab){
  if(tab!=0&&tab!=1)return autoRead(tab);
  return "(()=>{const result="+(tab==1?autoReadWithMuseProbe():autoRead(0))+";try{"+
   (tab==0?"result.gptDiag="+gptBackgroundProbe()+";":"")+
   """
   const now=performance.now(),key='__colosseumTimingProbe_v1';
   let p=window[key];
   if(!p){p={started:now,done:false,lag:-1};window[key]=p;
    setTimeout(()=>{p.done=true;p.lag=Math.max(0,Math.round(performance.now()-p.started-1000));},1000);
   }
   result.timerDiag={pending:!p.done,ageMs:Math.round(now-p.started),lagMs:p.lag};
   if(p.done)delete window[key];
   """+"}catch(e){}return result;})()";
 }
 private static String readMode(int tab,boolean selectedOnly,boolean auto){
  return prelude(tab)+"const selectedOnly="+selectedOnly+";const auto="+auto+";"+(tab==0?"""
   if(!scope){
    const raw=String(document.body?.innerText||'');
    const compact=raw.replace(/\\s+/g,'');
    const english=raw.toLowerCase();
    if(compact.includes('一時的な制限により、このチャットを読み込めません')||
       (english.includes('temporary restriction')&&(english.includes('cannot load this chat')||english.includes('unable to load this chat')||english.includes('this chat cannot be loaded'))))
      return {status:'service_restricted',reason:'temporary_restriction'};
   }
   """:"")+"""
   if(!scope)return {status:'composer_missing',count:matchingCount,scopes:scopeCount};
   """+(tab==1?"""
   if(auto){const failed=museDeliveryProblem();if(failed)return failed;}
   """:"")+"""
   if(busy())return {status:'generating'};
   const chosen=String(window.getSelection()||'').trim();
   if(!auto&&chosen)return {status:'ok',text:chosen,kind:'selection'};
   if(selectedOnly)return {status:'selection_required'};
   """+(tab==0?"""
   const turns=list(document,'[data-virtualized-turn]');
   if(!turns.length)return {status:'turn_missing'};
   const last=turns[turns.length-1];
   const rawBodies=list(last,'[data-response-body]');
   const roots=rawBodies.length?rawBodies:list(last,'[data-message-author-role="assistant"]');
   // Nested wrappers must not repeat the same visible text.
   const bodies=roots.filter(e=>!roots.some(other=>other!==e&&other.contains?.(e)));
   if(!bodies.length)return {status:'response_missing',reason:'assistant_body_missing',bodyCount:0};
   const state=last.querySelector('[data-talvt-turn-state]');
   if(!state||state.getAttribute('data-talvt-turn-state')!=='complete')return {status:'turn_not_complete'};
   const ids=[...new Set(bodies.flatMap(e=>{
    const markers=[e,...list(e,'[data-chatgpt-selection-message-id]')];
    const found=markers.map(m=>m.getAttribute('data-chatgpt-selection-message-id')||'').filter(Boolean);
    if(!found.length&&e.getAttribute('data-message-author-role')==='assistant'&&e.getAttribute('data-message-id'))found.push(e.getAttribute('data-message-id'));
    return found;
   }))];
   // A distinct assistant ID may be an alternative answer. Never concatenate alternatives blindly.
   if(ids.length>1)return {status:'response_ambiguous',reason:'multiple_assistant_ids',bodyCount:bodies.length,idCount:ids.length};
   const texts=[...new Set(bodies.map(e=>norm(e.innerText)).filter(Boolean))];
   const text=texts.join('\\n\\n');
   const users=auto?list(last,'[data-search-result-target]').filter(e=>!e.closest('[data-response-body]')):[];
   const parts=users.length===1?list(users[0],'.whitespace-pre-wrap'):[];
   const user=parts.length===1?norm(parts[0].innerText):users.length===1&&parts.length===0?norm(users[0].innerText):'';
   const userSource=parts.length===1?'gpt_text':users.length===1&&parts.length===0?'gpt_target':'gpt_ambiguous';
   const turn=last.querySelector('[data-turn-key]');
   const userId=last.getAttribute('data-turn-key')||turn?.getAttribute('data-turn-key')||'';
   return text&&ids.length===1?{status:'ok',text,kind:'candidate',id:ids[0],user,userId,userSource,userCount:users.length,userParts:parts.length,bodyCount:bodies.length}:{status:'no_reply',reason:!text?'assistant_body_empty':'assistant_id_missing',bodyCount:bodies.length};
   """:"""
   const logs=list(document,'[role="log"]');
   if(logs.length!==1)return {status:'log_ambiguous'};
   const log=logs[0];
   if(getComputedStyle(log).flexDirection==='column-reverse')return {status:'order_ambiguous'};
   const items=list(log,'[data-message-item][data-message-role]');
   if(!items.length)return {status:'turn_missing',turns:0};
   const last=items[items.length-1];
   const lastRole=last.getAttribute('data-message-role')==='assistant'?'assistant':last.getAttribute('data-message-role')==='user'?'user':'other';
   if(lastRole!=='assistant')return {status:'no_reply',lastRole,turns:items.length,reason:'latest_not_assistant'};
   // Muse may render text and file presentations as separate items of one reply.
   // Read only the contiguous latest assistant turn; never cross a user boundary.
   const turnId=last.getAttribute('data-message-turn-id')||'';
   const group=[last];
   if(turnId){
    for(let i=items.length-2;i>=0;i--){
     const item=items[i];
     if(item.getAttribute('data-message-role')!=='assistant'||item.getAttribute('data-message-turn-id')!==turnId)break;
     group.unshift(item);
    }
   }
   if(group.some(e=>e.getAttribute('aria-busy')==='true'||list(e,'[data-hatch-markdown-streaming="true"],[aria-busy="true"]').length))return {status:'generating',lastRole,turns:items.length};
   const bodies=[...new Set(group.flatMap(e=>list(e,'[data-hatch-assistant-message-body]')))];
   const artifacts=[...new Set(group.flatMap(e=>list(e,'[data-testid="hatch-chat-attachment-presentation-file"]')))].length;
   const plainText=norm(bodies.map(e=>e.innerText||'').filter(s=>norm(s)).join('\\n\\n'));
   const notice=artifacts?'[成果物カード '+artifacts+'件（ファイル未転送）]':'';
   const text=[plainText,notice].filter(Boolean).join('\\n\\n');
   if(!bodies.length&&!artifacts)return {status:'response_missing'};
   // The nearest preceding user item owns the prompt, not the assistant-group controls.
   const previous=auto?items.slice(0,items.length-group.length).reverse().find(e=>e.getAttribute('data-message-role')==='user'):null;
   const bubbles=previous?list(previous,'.bg-chat-user-bubble'):[];
   const parts=bubbles.length===1?list(bubbles[0],'p.whitespace-pre-wrap'):[];
   const plain=bubbles.length===1&&parts.length===0?list(bubbles[0],'[data-hatch-plain-text]'):[];
   const user=parts.length===1?norm(parts[0].innerText):plain.length===1?norm(plain[0].innerText):'';
   const userSource=parts.length===1?'muse_paragraph':plain.length===1?'muse_plain':!previous?'muse_user_missing':'muse_ambiguous';
   const userId=previous?.getAttribute('data-message-id')||'';
   const userRows=items.filter(e=>e.getAttribute('data-message-role')==='user');
   const prior=previous?userRows[userRows.indexOf(previous)-1]:null;
   const musePriorUserId=prior?.getAttribute('data-message-id')||'';
   const museUserIds=userRows.map(e=>e.getAttribute('data-message-id')||'');
   const museAdjacent=!!previous&&items[items.length-group.length-1]===previous;
   const museUnique=!!userId&&museUserIds.filter(x=>x===userId).length===1;
   return text?{status:'ok',text,kind:'candidate',id:turnId?'muse-turn:'+turnId:last.getAttribute('data-message-id')||'',user,userId,userSource,musePriorUserId,museUserIds,museAdjacent,museUnique,userCount:bubbles.length,userParts:parts.length||plain.length,lastRole,turns:items.length,artifactCount:artifacts,groupItems:group.length}:{status:'no_reply',lastRole,turns:items.length,reason:'assistant_body_empty'};
   """)+"})()";
 }


 static String restoreProbe(int tab){
  if(tab==5)return ClaudeScripts.restore();
  if(tab==4)return DeepSeekScripts.restore();
  if(tab==3)return GrokScripts.restore();
  return prelude(tab)+"""
   if(document.readyState!=='complete')return {status:'document_loading'};
   if(!scope||list(scope,editorSelector).filter(usable).length!==1)return {status:'composer_missing'};
   """+(tab==0?"""
   const turns=list(document,'[data-virtualized-turn]');
   if(!turns.length)return {status:'turn_missing',turns:0};
   const last=turns[turns.length-1];
   const users=list(last,'[data-search-result-target]').filter(e=>!e.closest('[data-response-body]'));
   const bodies=list(last,'[data-response-body]');
   if(!users.length&&!bodies.length)return {status:'turn_not_rendered',turns:turns.length};
   return {status:'restored',turns:turns.length,lastRole:bodies.length?'assistant':'user'};
   """:"""
   const logs=list(document,'[role="log"]');
   if(logs.length!==1||getComputedStyle(logs[0]).flexDirection==='column-reverse')return {status:'log_ambiguous'};
   const items=list(logs[0],'[data-message-item][data-message-role]');
   if(!items.length)return {status:'turn_missing',turns:0};
   const last=items[items.length-1],role=last.getAttribute('data-message-role');
   if(!last.getAttribute('data-message-id')||!['user','assistant'].includes(role))return {status:'turn_not_rendered',turns:items.length};
   return {status:'restored',turns:items.length,lastRole:role};
   """)+"})()";
 }
 static String posted(int tab){return postedMode(tab,false);}
 // Before writing, only a stable current user-post marker and usable composer are required.
 static String destination(int tab){return tab==5?ClaudeScripts.destination():postedMode(tab,true);}
 private static String postedMode(int tab,boolean destination){
  if(tab==5)return ClaudeScripts.posted();
  if(tab==4)return DeepSeekScripts.posted();
  if(tab==3)return GrokScripts.posted();
  return prelude(tab)+"const destination="+destination+";"+"""
   if(destination){
    if(!scope){
     const raw=String(document.body?.innerText||'');
     if(raw.replace(/\\s+/g,'').includes('一時的な制限により、このチャットを読み込めません')||/temporary restriction/i.test(raw))return {status:'service_restricted'};
     return {status:'composer_missing'};
    }
    if(busy())return {status:'generating'};
    if(list(scope,editorSelector).filter(usable).length!==1)return {status:'composer_ambiguous'};
   }
   """+(tab==0?"""
   const turns=list(document,'[data-virtualized-turn]');
   if(!turns.length)return {status:'empty'};
   const last=turns[turns.length-1],users=list(last,'[data-search-result-target]').filter(e=>!e.closest('[data-response-body]'));
   const parts=users.length===1?list(users[0],'.whitespace-pre-wrap'):[];
   const user=parts.length===1?norm(parts[0].innerText):users.length===1&&parts.length===0?norm(users[0].innerText):'';
   const turn=last.querySelector('[data-turn-key]');
   const marker=last.getAttribute('data-turn-key')||turn?.getAttribute('data-turn-key')||'';
   if(destination)return marker?{status:'ready',marker}:{status:'post_marker_missing'};
   return user?{status:'posted',user,marker}:{status:'unknown'};
   """:"""
   const logs=list(document,'[role="log"]');if(logs.length!==1||getComputedStyle(logs[0]).flexDirection==='column-reverse')return {status:'unknown'};
   const items=list(logs[0],'[data-message-item][data-message-role]');
   if(!items.length)return {status:'empty'};
   if(!destination){const failed=museDeliveryProblem();if(failed)return failed;}
   const previous=items.slice().reverse().find(e=>e.getAttribute('data-message-role')==='user');
   const bubbles=previous?list(previous,'.bg-chat-user-bubble'):[];
   const parts=bubbles.length===1?list(bubbles[0],'p.whitespace-pre-wrap'):[];
   const plain=bubbles.length===1&&parts.length===0?list(bubbles[0],'[data-hatch-plain-text]'):[];
   const user=parts.length===1?norm(parts[0].innerText):plain.length===1?norm(plain[0].innerText):'';
   const marker=previous?.getAttribute('data-message-id')||'';
   if(destination)return marker?{status:'ready',marker}:{status:'post_marker_missing'};
   return user?{status:'posted',user,marker}:{status:'unknown'};
   """)+"})()";
 }
 static String blank(int tab){
  if(tab==5)return ClaudeScripts.blank();
  if(tab==4)return DeepSeekScripts.blank();
  if(tab==3)return GrokScripts.blank();
  return prelude(tab)+"""
   const allEditors=list(document,editorSelector).filter(usable);
   const info={ready:document.readyState,scopes:scopeCount,matching:matchingCount,source:scopeSource,editors:allEditors.length};
   if(document.readyState!=='complete')return {status:'not_ready',reason:'document_loading',...info};
   if(!scope)return {status:'not_ready',reason:'composer_missing',...info};
   if(busy())return {status:'not_ready',reason:'generating',...info};
   const fields=list(scope,editorSelector).filter(usable);
   if(fields.length!==1)return {status:'not_blank',reason:'editor_count',fields:fields.length,...info};
   if(norm(fields[0].isContentEditable?fields[0].innerText:fields[0].value))return {status:'not_blank',reason:'draft_exists',...info};
   """+(tab==0?"""
   if(location.pathname!=='/')return {status:'not_blank',reason:'not_home_route',...info};
   const totalTurns=document.querySelectorAll('[data-virtualized-turn],[data-response-body],[data-message-author-role]').length;
   const turns=list(document,'[data-virtualized-turn],[data-response-body],[data-message-author-role]').length;
   if(turns)return {status:'not_blank',reason:'existing_messages',turns,totalTurns,...info};
   return {status:'blank',turns,totalTurns,...info};
   """:"""
   if(location.pathname!=='/thread/new')return {status:'not_blank',reason:'not_new_route',...info};
   const logs=list(document,'[role="log"]');
   if(logs.length!==1)return {status:'not_blank',reason:'log_count',logs:logs.length,...info};
   const turns=document.querySelectorAll('[data-message-item],[data-hatch-assistant-message-body]').length;
   if(turns)return {status:'not_blank',reason:'existing_messages',turns,...info};
   return {status:'blank',turns,logs:logs.length,...info};
   """)+"""
   
   """+"})()";
 }

 static String write(int tab,String body,boolean send){return writeOwned(tab,body,send,"");}
 static String writeOwned(int tab,String body,boolean send,String token){
  if(tab==5)return ClaudeScripts.write(body,token);
  if(tab==4)return DeepSeekScripts.write(body);
  if(tab==3)return GrokScripts.write(body);
  return prelude(tab)+"const body="+JSONObject.quote(body)+";const send="+send+";const token="+JSONObject.quote(token)+";"+"""
   if(!scope)return {status:'composer_missing',count:matchingCount,scopes:scopeCount};
   if(busy())return {status:'generating'};
   const fields=list(scope,editorSelector).filter(usable);
   if(fields.length!==1)return {status:'composer_ambiguous',count:fields.length,scopes:scopeCount,matching:matchingCount};
   const el=fields[0];
   const val=()=>norm(el.isContentEditable?el.innerText:el.value);
   if(val())return {status:'draft_exists'};
   el.focus();let inserted=false;
   if(el.isContentEditable){
    const range=document.createRange();range.selectNodeContents(el);range.collapse(false);
    const sel=window.getSelection();sel.removeAllRanges();sel.addRange(range);
    inserted=document.execCommand('insertText',false,body);
   }else{
    const setter=Object.getOwnPropertyDescriptor(HTMLTextAreaElement.prototype,'value')?.set;
    if(!setter)return {status:'unsupported'};
    setter.call(el,body);el.dispatchEvent(new Event('input',{bubbles:true}));inserted=true;
   }
   if(!el.isConnected)return {status:'verify_pending',reason:'editor_replaced',inserted:!!inserted};
   const check=inspectDraft(el,body);
   const owned=!!token&&el.isContentEditable&&(!!inserted||check.match!=='none');
   if(owned)bindDraft(token,el);
   return {status:check.match==='none'?'verify_pending':'filled',owned,inserted:!!inserted,...(owned?{observed:draftSnapshot(el)}:{}),...check};
   """+"})()";
 }

 // Only a still-live editor and its app-written token can authorize reuse/clear.
 static String ownedDraft(String token,String body,boolean clear){
  return prelude(0)+"const token="+JSONObject.quote(token)+";const body="+JSONObject.quote(body)+";const clear="+clear+";"+"""
   if(!scope||busy())return {status:'draft_unowned'};
   const fields=list(scope,editorSelector).filter(usable);
   if(fields.length!==1)return {status:'draft_unowned'};
   const el=fields[0];
   if(list(scope,'img,[data-testid*="attachment"],[data-testid*="file-preview"]').length)return {status:'draft_unowned'};
   if(!norm(el.innerText))return {status:'draft_empty'};
   const p=window.__colosseumOwnedDraft;
   if(!token||!p||!p.valid||p.token!==token||p.el!==el||inspectDraft(el,body).match==='none')return {status:'draft_unowned'};
   if(!clear)return {status:'draft_owned'};
   p.valid=false;
   el.focus();
   const range=document.createRange();range.selectNodeContents(el);
   const sel=window.getSelection();sel.removeAllRanges();sel.addRange(range);
   document.execCommand('delete',false,null);
   return {status:el.isConnected&&!norm(el.innerText)?'draft_cleared':'draft_clear_unconfirmed'};
   """+"})()";
 }
 // Durable recovery: Java supplies only a locally recorded, unsent draft
 // belonging to this exact conversation and preceding post. Observed text
 // may authorize clearing, NEVER sending a body that does not match.
 static String recoverDraft(String token,String body,String observedJson,boolean written,boolean clear){
  return prelude(0)+"const token="+JSONObject.quote(token)+";const body="+JSONObject.quote(body)+";const observed=JSON.parse("+JSONObject.quote(observedJson)+");const written="+written+";const clear="+clear+";"+"""
   if(!scope||busy())return {status:'draft_unowned',reason:'composer_unavailable'};
   const fields=list(scope,editorSelector).filter(usable);
   if(fields.length!==1)return {status:'draft_unowned',reason:'composer_ambiguous'};
   const el=fields[0];
   if(list(scope,'img,[data-testid*="attachment"],[data-testid*="file-preview"]').length)return {status:'draft_unowned',reason:'attachment_present'};
   const snapshot=draftSnapshot(el);
   if(!snapshot.raw&&!norm(el.textContent)&&!norm(snapshot.structural))return {status:'draft_empty'};
   const check=inspectDraft(el,body),bodyMatch=check.match!=='none';
   const p=window.__colosseumOwnedDraft;
   if(!token||!written||p&&p.token===token&&(p.humanEdited||!p.valid&&!p.clearing))return {status:'draft_unowned',reason:'ownership_invalid',...check};
   if(p&&p.token!==token&&p.valid)return {status:'draft_unowned',reason:'other_live_draft',...check};
   const snapshotMatch=!!observed&&typeof observed.raw==='string'&&!!observed.raw&&snapshot.raw===observed.raw
     &&(snapshot.structural===null||observed.structural===null||snapshot.structural===observed.structural);
   if(!bodyMatch&&!snapshotMatch)return {status:'draft_unowned',reason:'body_and_snapshot_mismatch',...check};
   const current=p&&p.token===token&&p.el===el&&p.valid?p:bindDraft(token,el);
   if(!clear)return {status:'draft_owned',bodyMatch,matchKind:bodyMatch?'body':'observed_only',...check};
   current.clearing=true;current.valid=false;
   el.focus();
   const range=document.createRange();range.selectNodeContents(el);
   const sel=window.getSelection();sel.removeAllRanges();sel.addRange(range);
   current.mutating=true;
   try{document.execCommand('delete',false,null);}finally{current.mutating=false;}
   // The next independent polls decide whether the draft stayed empty.
   return {status:'draft_clear_requested',bodyMatch};
   """+"})()";
 }
 // ARENA text delivery: START authorizes replacing the current GPT text draft.
 // Replace the entire selection immediately before clicking, in one DOM task.
 // No ownership token or exact paragraph reconstruction is required.
 static String replaceAndSendGpt(String body){
  return prelude(0)+"const body="+JSONObject.quote(body)+";"+"""
   if(!scope)return {status:'composer_missing'};
   if(busy())return {status:'generating'};
   const fields=list(scope,editorSelector).filter(usable);
   if(fields.length!==1)return {status:'composer_ambiguous',count:fields.length};
   const el=fields[0];
   if(!el.isContentEditable||!norm(body))return {status:'input_failed'};
   const attachments=()=>list(scope,'img,[data-testid*="attachment"],[data-testid*="file-preview"]').length;
   if(attachments())return {status:'attachment_present'};
   const previous=norm(el.innerText).length;
   el.focus();
   const range=document.createRange();range.selectNodeContents(el);
   const sel=window.getSelection();sel.removeAllRanges();sel.addRange(range);
   const inserted=document.execCommand('insertText',false,body);
   if(!inserted)return {status:'input_failed',reason:'insertText_rejected'};
   const after=list(scope,editorSelector).filter(usable);
   if(!el.isConnected||after.length!==1||after[0]!==el||!norm(el.innerText))return {status:'send_wait',reason:'editor_settling'};
   if(busy())return {status:'generating'};
   if(attachments())return {status:'attachment_present'};
   const candidates=list(scope,'button').filter(e=>/^(send|send message|送信|メッセージを送信)$/i.test(label(e))||e.getAttribute('data-testid')==='send-button');
   const enabled=candidates.filter(usable);
   const metrics={previous,expected:body.length,actual:norm(el.innerText).length};
   if(candidates.length>1||enabled.length>1)return {status:'send_ambiguous',count:candidates.length,enabled:enabled.length,...metrics};
   if(enabled.length!==1)return {status:'send_wait',count:candidates.length,enabled:enabled.length,...metrics};
   enabled[0].click();
   return {status:'sent_click',count:1,enabled:1,...metrics};
   """+"})()";
 }
 // One check per invocation; Java owns the bounded wait and issues at most one click.
 static String sendPrepared(int tab,String body,boolean click){return sendPrepared(tab,body,click,false);}
 static String sendPrepared(int tab,String body,boolean click,boolean requireImage){return sendPrepared(tab,body,click,requireImage,"",true);}
 static String sendPrepared(int tab,String body,boolean click,boolean requireImage,String attachmentName,boolean isImage){return sendPreparedOwned(tab,body,click,requireImage,attachmentName,isImage,"");}
 static String sendPreparedOwned(int tab,String body,boolean click,boolean requireImage,String attachmentName,boolean isImage,String token){
  if(requireImage&&tab!=0&&tab!=1)throw new IllegalArgumentException("image target");
  if(tab==5)return ClaudeScripts.send(body,click,token);
  if(tab==4)return DeepSeekScripts.send(body,click);
  if(tab==3)return GrokScripts.send(body,click);
  return prelude(tab)+(requireImage?imageGateFunction()+fileGateFunction()+"if(fileGate(scope,"+tab+","+JSONObject.quote(attachmentName)+","+isImage+").imageState!=='preview_ready')return {status:'attachment_not_ready'};":"")+"const body="+JSONObject.quote(body)+";const click="+click+";const token="+JSONObject.quote(token)+";"+"""
   if(!scope)return {status:'composer_missing',count:matchingCount,scopes:scopeCount};
   if(busy())return {status:'generating'};
   const fields=list(scope,editorSelector).filter(usable);
   if(fields.length!==1)return {status:'composer_ambiguous',count:fields.length,scopes:scopeCount,matching:matchingCount};
   const el=fields[0];
   const check=inspectDraft(el,body);
   if(check.match==='none')return {status:'draft_changed',...check};
   if(token){const p=window.__colosseumOwnedDraft;if(!p||!p.valid||p.token!==token||p.el!==el||list(scope,'img,[data-testid*="attachment"],[data-testid*="file-preview"]').length)return {status:'draft_changed',reason:'ownership_changed',...check};}
   const candidates=list(scope,'button').filter(e=>/^(send|send message|送信|メッセージを送信)$/i.test(label(e))||e.getAttribute('data-testid')==='send-button');
   const enabled=candidates.filter(usable);
   if(candidates.length>1||enabled.length>1)return {status:'send_ambiguous',count:candidates.length,enabled:enabled.length};
   if(enabled.length!==1)return {status:'send_wait',count:candidates.length,enabled:enabled.length};
   if(!click)return {status:'send_ready',count:1,enabled:1,...check};
   enabled[0].click();
   return {status:'sent_click',count:1,enabled:1,...check};
   """+"})()";
 }
}
