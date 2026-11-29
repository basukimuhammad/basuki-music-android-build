#!/usr/bin/env node
'use strict';
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const path = require('node:path');

const playerPath = path.join(process.cwd(), 'web', 'player.html');
const source = fs.readFileSync(playerPath, 'utf8');
function extractFunction(name) {
  const marker = 'function ' + name + '(';
  const start = source.indexOf(marker);
  assert.notEqual(start, -1, 'missing function ' + name);
  const open = source.indexOf('{', start);
  assert.notEqual(open, -1, 'missing body for ' + name);
  let depth = 0;
  for (let i = open; i < source.length; i++) {
    if (source[i] === '{') depth++;
    else if (source[i] === '}') {
      depth--;
      if (depth === 0) return source.slice(start, i + 1);
    }
  }
  throw new Error('unterminated function ' + name);
}

// Validate every embedded player script parses as JavaScript.
const scriptMatches = [...source.matchAll(/<script(?:\s[^>]*)?>([\s\S]*?)<\/script>/gi)];
assert.ok(scriptMatches.length, 'no script block found in player.html');
for (const match of scriptMatches) new vm.Script(match[1]);

// Load the real pure helper functions from player.html.
const context = {
  Math, Number, String, isFinite,
  lyMatch: (item, pair) => item.trackName === pair.t && item.artistName === pair.a
};
vm.createContext(context);
vm.runInContext(extractFunction('lyParseLrc'), context);
vm.runInContext(extractFunction('lySig'), context);
vm.runInContext(extractFunction('lyCandidate'), context);

const lrc = '[00:01.00] First line\n[00:03.00] Second line\n[00:05.00] Third line';
const a = [{time:1,text:'First'},{time:2,text:'Second'},{time:3,text:'Third'}];
const sameShapeDifferentText = [{time:1,text:'First'},{time:2,text:'Changed'},{time:3,text:'Third'}];
const sameTextDifferentTime = [{time:1.2,text:'First'},{time:2,text:'Second'},{time:3,text:'Third'}];
assert.notEqual(context.lySig(a), context.lySig(sameShapeDifferentText), 'lyric text must affect cache identity');
assert.notEqual(context.lySig(a), context.lySig(sameTextDifferentTime), 'every timestamp must affect cache identity');

const pair = {t:'Demo Song', a:'Demo Artist'};
const good = {trackName:'Demo Song',artistName:'Demo Artist',duration:181.8,syncedLyrics:lrc,instrumental:false};
assert.ok(context.lyCandidate(good, pair, 180), 'candidate within 2.5 seconds should pass');
assert.equal(context.lyCandidate({...good,duration:184}, pair, 180), null, 'candidate over 2.5 seconds must be rejected');
assert.equal(context.lyCandidate({...good,trackName:'Different Song'}, pair, 180), null, 'wrong title must be rejected');
assert.equal(context.lyCandidate({...good,syncedLyrics:null,plainLyrics:'plain'}, pair, 180), null, 'plain lyrics must not be assigned fake timestamps');
assert.equal(context.lyCandidate({...good,instrumental:true}, pair, 180), null, 'instrumental record must be rejected');

assert.ok(!/function\s+lyFallback\s*\(/.test(source), 'legacy concurrent fallback must be removed');
assert.ok(!/function\s+lyShowPlain\s*\(/.test(source), 'plain lyric timestamp fabrication must be removed');
assert.ok(!/lyFallback\s*\(m\)/.test(source), 'loadTrack must not launch a second lyric lookup');
assert.ok(source.includes('/api/get?track_name='), 'exact track + artist + duration lookup must be present');
assert.ok(source.includes("lyKey = String(curVid || '') + '|' + lySig(LY);"), 'cache key must include the full lyric signature');
assert.equal((source.match(/lyRefine\(m\)/g) || []).length, 2, 'one resolver definition and one loadTrack call expected');
assert.ok(!source.includes('bd <= 12') && !source.includes('bd <= 75'), 'loose 12/75 second fallback thresholds must be gone');

const loadStart = source.indexOf('  function loadTrack(m, auto) {');
const loadEnd = source.indexOf('  // ----- Lagu yang diunduh', loadStart);
assert.ok(loadStart >= 0 && loadEnd > loadStart, 'loadTrack block not found');
const loadBlock = source.slice(loadStart, loadEnd);
assert.ok(loadBlock.indexOf("addEventListener('loadedmetadata'") < loadBlock.indexOf('au.src = m.audioUrl;'), 'metadata listener must be registered before assigning audio src');

console.log('PASS: player.html JavaScript syntax');
console.log('PASS: lyric cache identity covers every line and timestamp');
console.log('PASS: only matching timestamped records within 2.5s are accepted');
console.log('PASS: fake plain-lyrics timing and competing fallback are removed');
console.log('NOTE: these are code/unit tests; real song-vocal alignment still requires end-to-end listening tests.');
