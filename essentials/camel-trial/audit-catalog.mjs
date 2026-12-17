import { readFileSync } from 'node:fs';
const file = process.argv[2];
if (!file) throw new Error('Usage: node audit-catalog.mjs catalog.json');
const {works} = JSON.parse(readFileSync(file, 'utf8'));
if (!Array.isArray(works) || works.some(w => typeof w.name !== 'string' || typeof w.status !== 'string')) throw new Error('Unexpected catalog shape');
const counts = Object.fromEntries(['current','future','old'].map(s=>[s,works.filter(w=>w.status===s).length]));
const current=works.filter(w=>w.status==='current');
const wanted=['Automation Foundation','Big Fish Social / E5','Jack Rabbit','Opportunity Engine','KeyOSX','GAEM.OS (FlintAI)','Almanac','HomeLink Services'];
const components=wanted.map(name=>{
 const w=works.find(v=>v.name===name);
 return w?{name,status:w.status,catalogRole:w.tagline||null,registeredUrl:w.primary_url||null,needsReview:Boolean(w.needs_review)}:{name,status:'not found'};
});
const aliases=works.filter(w=>/^global connect enterprises?$/i.test(w.name)).map(w=>({name:w.name,url:w.primary_url}));
console.log(JSON.stringify({total:works.length,counts,currentWithoutRegisteredUrl:current.filter(w=>!(w.primary_url||'').trim()).length,components,globalConnectRecords:aliases,limitations:'Catalog metadata only: does not prove service availability, credentials, or connector functionality.'},null,2));
