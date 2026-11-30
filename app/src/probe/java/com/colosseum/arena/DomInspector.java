package com.colosseum.arena;

/** User-triggered, read-only developer diagnostics. Never reads form values,
 * cookies, storage, hidden raw HTML or network traffic. */
final class DomInspector {
 static String script(boolean includeText){return "(()=>{const includeText="+includeText+";"+"""
 try{
   const lines=[];
   const clean=s=>String(s||'').replace(/\\s+/g,' ').trim();
   const safeToken=s=>/^[-A-Za-z0-9_:.@]{1,90}$/.test(s)&&!/[a-f0-9]{24,}/i.test(s)&&!/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}/i.test(s);
   const shown=e=>{if(!e||!e.isConnected||!e.getClientRects().length)return false;const s=getComputedStyle(e);return s.visibility!=='hidden'&&s.display!=='none';};
   const screen=e=>{const r=e.getBoundingClientRect();return r.bottom>0&&r.right>0&&r.top<innerHeight&&r.left<innerWidth;};
   const all=s=>Array.from(document.querySelectorAll(s));
   const query=s=>all(s).filter(shown);
   const states=['data-message-author-role','data-message-role','data-message-side','data-message-groupable','data-message-group-position','data-chat-bubble-surface-position','data-chat-bubble-surface-index','data-chat-bubble-surface-count','data-talvt-turn-state','data-hatch-markdown-streaming','data-state','data-slot','data-composer-input-variant','data-hatch-composer-variant','data-hatch-shell-hydration-state','aria-live','aria-busy','aria-disabled','aria-expanded','aria-pressed','role','type','contenteditable'];
   const stateValue=v=>/^(?:true|false|user|assistant|human|system|tool|developer|left|right|start|end|middle|first|last|single|only|complete|completed|done|idle|ready|pending|loading|streaming|generating|finished|running|error|stopped|success|open|closed|on|off|polite|assertive|none|log|article|textbox|button|status|presentation|main|feed|submit|text|search|default|stacked|single-line|multiline|[0-9]{1,3})$/i.test(v);
   const q=s=>String(s).replace(/&/g,'&amp;').replace(/"/g,'&quot;').replace(/</g,'&lt;').replace(/>/g,'&gt;');
   function tag(e){
     let a=[];
     for(const k of ['id','class','data-testid']){
       if(!e.hasAttribute(k))continue;
       let v=e.getAttribute(k)||'';
       if(k==='class')v=v.split(/\\s+/).filter(safeToken).slice(0,5).join(' ');
       else if(!safeToken(v))v='[redacted]';
       if(v)a.push(k+'="'+q(v)+'"');
     }
     for(const k of states){
       if(!e.hasAttribute(k))continue;
       const v=e.getAttribute(k)||'';
       a.push(k+'="'+q(!v?'[present]':stateValue(v)?v:'[value omitted]')+'"');
     }
     const names=Array.from(e.attributes).map(a=>a.name).filter(n=>n.startsWith('data-')&&!states.includes(n)&&n!=='data-testid'&&safeToken(n)).slice(0,16);
     if(names.length)a.push('attrs="'+names.join(' ')+'"');
     return '<'+e.tagName.toLowerCase()+(a.length?' '+a.join(' '):'')+'>';
   }
   function path(e,depth=5){
     const p=[];for(let a=e;a&&p.length<depth;a=a.parentElement)p.unshift(tag(a));return p.join(' > ');
   }
   function label(e){
     const result=[];
     for(const k of ['aria-label','title']){
       const v=clean(e.getAttribute(k));
       if(!v)continue;
       if(/^(?:send(?: message| prompt)?|stop(?: generating| generation| response)?|copy(?: message| response)?|regenerate|retry|voice(?: mode)?|start voice|dictate|submit|cancel|attach(?: files)?|送信|メッセージを送信|回答を停止|生成を停止|停止|コピー|再生成|再試行|音声|音声モード|添付|キャンセル)$/i.test(v))result.push(k+'='+v);
       else result.push(k+'=[present; value omitted]');
     }
     return result.join(' ');
   }
   function section(title,s,limit,depth=4){
     const raw=all(s),visible=raw.filter(shown);
     lines.push('','['+title+'] total='+raw.length+' rendered='+visible.length+' onScreen='+visible.filter(screen).length);
     for(const e of visible.slice(-limit))lines.push(path(e,depth)+(e.matches('button,[role="button"]')?' / '+label(e)+' disabled='+Boolean(e.disabled||e.getAttribute('aria-disabled')==='true'):''));
     return visible;
   }
   const roots=section('document regions','main,[role="main"],[role="log"],[role="feed"],[data-hatch-chat-column],[data-thread-scroll-footer]',8,3);
   lines.unshift('host='+location.hostname,'readyState='+document.readyState,'mode='+(includeText?'STRUCTURE + TEST TEXT':'STRUCTURE ONLY'),'viewport='+innerWidth+'x'+innerHeight);
   const markers='[data-message-author-role],[data-message-item],[data-content-search-unit-key],[data-talvt-turn-state],[data-hatch-assistant-message-body],[data-hatch-markdown-streaming]';
   const items=section('message and turn structures',markers,14,6);
   const inputs=section('input structures (no values)','textarea,[contenteditable="true"],[role="textbox"]',6,5);
   const controls='[data-composer-input],[data-composer-input-layout],[data-composer-trailing-controls],[data-hatch-composer-root],[data-hatch-composer-chrome]';
   section('composer regions',controls,8,3);
   const composerButtons=query('button,[role="button"]').filter(e=>e.closest(controls)||Array.from(e.attributes).some(a=>a.name.startsWith('data-composer-')));
   lines.push('','[composer controls] rendered='+composerButtons.length);
   for(const e of composerButtons.slice(-16))lines.push(path(e,4)+' / '+label(e)+' disabled='+Boolean(e.disabled||e.getAttribute('aria-disabled')==='true'));
   const stateSelector='[data-talvt-turn-state],[data-hatch-markdown-streaming],[aria-busy="true"],[data-composer-voice-start],[data-testid="stop-button"],[data-testid="stop-generating-button"],[data-testid="send-button"]';
   const stateEls=query(stateSelector);
   lines.push('','[state markers] rendered='+stateEls.length);
   for(const e of stateEls.slice(-14))lines.push(path(e,2)+' / '+label(e));
   const countKeys=['data-message-author-role','data-message-item','data-content-search-unit-key','data-talvt-turn-state','data-hatch-assistant-message-body','data-hatch-markdown-streaming','aria-busy'];
   const summary=countKeys.map(k=>{const a=query('['+k+']');const v=a.slice(-5).map(e=>{const x=e.getAttribute(k)||'';return !x?'present':stateValue(x)?x:'present';});return k+'='+a.length+(v.length?' ('+v.join(',')+')':'');}).concat(['inputs='+inputs.length,'composerButtons='+composerButtons.length,'controls='+composerButtons.map(e=>label(e)).filter(Boolean).slice(-8).join('; ')]).join(' | ');
   lines.push('','[state summary]',summary);
   const candidates=query('article,[role="article"],p,pre,blockquote,[data-testid],[data-message-item],[data-content-search-unit-key],[data-talvt-turn-state],[data-hatch-assistant-message-body],[data-hatch-markdown-streaming]');
   lines.push('','[document-wide content candidates] rendered='+candidates.length);
   for(const e of candidates.slice(-14))lines.push(path(e,4));
   if(includeText){
     lines.push('','[visible test text fragments — review before sharing]');
     const excluded='script,style,noscript,textarea,input,select,button,[role="button"],[contenteditable="true"],[role="textbox"],nav,header,footer,aside,form,[role="navigation"],[role="dialog"],[data-copy-exclude],[aria-hidden="true"],.sr-only';
     const walker=document.createTreeWalker(document.body,NodeFilter.SHOW_TEXT);
     const fragments=[];let n,scanned=0;
     while((n=walker.nextNode())&&scanned++<24000){
       const e=n.parentElement;if(!e||e.closest(excluded)||!shown(e)||!screen(e))continue;
       const text=clean(n.nodeValue);if(!text)continue;
       fragments.push({p:path(e,5),text:text.slice(0,350)});
       if(fragments.length>12)fragments.shift();
     }
     for(const v of fragments)lines.push(v.p+'\\n  TEXT: '+v.text);
     lines.push('Fragments='+fragments.length+' / bounded to on-screen text; not a transcript.');
   }
   lines.push('','No raw HTML, form values, cookies, storage or network requests. Current document only; iframe/shadow content not inspected.');
   // Bound sections separately so the final state and text are not lost to a verbose early section.
   let out=[],used=0;
   for(const l of lines){let v=l.length>1100?l.slice(0,1100)+' [line truncated]':l;if(used+v.length>54000){out.push('[report truncated]');break;}out.push(v);used+=v.length+1;}
   return JSON.stringify({status:'ok',report:out.join('\\n'),summary:summary.slice(0,3500)});
 }catch(e){return JSON.stringify({status:'script_error'});}
 """+"})()";}
}
