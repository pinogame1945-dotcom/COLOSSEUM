package com.colosseum.arena;

/** One-shot, user-triggered inspection of the currently displayed document.
 * No cookies, storage, form values, network requests or background polling. */
final class DomInspector {
 static String script(boolean includeText){return "(()=>{const includeText="+includeText+";"+"""
 try{
   const lines=[];
   const visible=e=>{if(!e||!e.isConnected||!e.getClientRects().length)return false;const s=getComputedStyle(e);return s.display!=='none'&&s.visibility!=='hidden';};
   const clean=s=>String(s||'').replace(/\\\\s+/g,' ').trim();
   const token=s=>/^[A-Za-z0-9_:.@/\\\\-]{1,90}$/.test(s)&&!/[a-f0-9]{24,}/i.test(s)&&!/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}/i.test(s);
   const attrKeys=['id','class','role','type','contenteditable','data-testid','data-message-author-role','aria-live','aria-disabled','aria-busy'];
   const quote=s=>s.replace(/&/g,'&amp;').replace(/"/g,'&quot;').replace(/</g,'&lt;').replace(/>/g,'&gt;');
   function tag(e){
     let attrs=[];
     for(const k of attrKeys){
       if(!e.hasAttribute(k))continue;
       let v=e.getAttribute(k)||'';
       if(k==='class')v=v.split(/\\\\s+/).filter(token).slice(0,8).join(' ');
       else if(!token(v))v='[redacted]';
       if(v)attrs.push(k+'="'+quote(v)+'"');
     }
     const names=Array.from(e.attributes).map(a=>a.name).filter(n=>n.startsWith('data-')&&!attrKeys.includes(n)&&token(n)).slice(0,10);
     if(names.length)attrs.push('data-attribute-names="'+names.join(' ')+'"');
     return '<'+e.tagName.toLowerCase()+(attrs.length?' '+attrs.join(' '):'')+'>';
   }
   function path(e){let a=[];for(let p=e;p&&a.length<5;p=p.parentElement){a.unshift(tag(p));}return a.join(' > ');}
   function section(title,items,limit){
     lines.push('','['+title+'] count='+items.length);
     for(let i=Math.max(0,items.length-limit);i<items.length;i++)lines.push('#'+(i+1)+' '+path(items[i]));
   }
   const query=s=>Array.from(document.querySelectorAll(s)).filter(visible);
   lines.push('host='+location.hostname,'readyState='+document.readyState,'mode='+(includeText?'STRUCTURE + VISIBLE TEST TEXT':'STRUCTURE ONLY'));
   const roles=query('[data-message-author-role]');
   section('message-role markers',roles,12);
   const region=query('main,[role="main"],article,[role="article"],[role="log"],[role="feed"],[aria-live]');
   section('content regions',region,12);
   const edit=query('textarea,input,[contenteditable="true"],[role="textbox"]').filter(e=>e.tagName!=='INPUT'||['text','search'].includes(e.type));
   section('input structures (no values)',edit,12);
   const buttons=query('button,[role="button"]');
   section('button structures',buttons,24);
   const root=document.querySelector('main,[role="main"]')||document.body;
   if(root){
     const candidates=Array.from(root.querySelectorAll('article,section,div,p,li,pre,blockquote,[role="article"],[data-testid]')).slice(-3500).filter(visible);
     const marked=candidates.filter(e=>e.tagName!=='DIV'||e.hasAttribute('data-testid')||e.hasAttribute('role')||e.hasAttribute('data-message-author-role')||/(message|chat|answer|response|markdown|prose|turn|bubble|conversation)/i.test(String(e.className||'')));
     section('content structure candidates',marked,35);
     if(includeText){
       lines.push('','[visible test text fragments — review before sharing]');
       const excluded='script,style,noscript,textarea,input,select,button,[role="button"],[contenteditable="true"],[role="textbox"],nav,header,footer,aside,form,[role="navigation"],[role="dialog"]';
       const walker=document.createTreeWalker(root,NodeFilter.SHOW_TEXT);
       const fragments=[];let n,scanned=0;
       while((n=walker.nextNode())&&scanned++<12000){
         const e=n.parentElement;
         if(!e||e.closest(excluded)||!visible(e))continue;
         const text=clean(n.nodeValue);if(!text)continue;
         fragments.push({p:path(e),text:text.slice(0,500)});
         if(fragments.length>55)fragments.shift();
       }
       for(const v of fragments)lines.push(v.p+'\\n  TEXT: '+v.text);
       lines.push('Text fragments are bounded and may be incomplete.');
     }
   }
   lines.push('','No form values, raw HTML, cookies or storage included. Current document only; iframe/shadow content not inspected.');
   const report=lines.join('\\n');
   return JSON.stringify({status:'ok',report:report.length>42000?report.slice(0,42000)+'\\n[report truncated]':report});
 }catch(e){return JSON.stringify({status:'script_error'});}
 """+"})()";}
}
