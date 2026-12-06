// Netlify build step: list supported audio files in /music into songs.json
const fs = require("fs");
const ok = /\.(mp3|m4a|aac|ogg|wav|flac)$/i;
let list = [];
try { list = fs.readdirSync("music").filter(f => ok.test(f)).sort(); } catch (e) {}
fs.writeFileSync("songs.json", JSON.stringify(list));
console.log("songs.json:", list.length, "songs");