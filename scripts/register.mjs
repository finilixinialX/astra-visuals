import fs from "node:fs";
import crypto from "node:crypto";

const FILE = "docs/accounts.json";
const title = (process.env.TITLE || "").trim();
const body = process.env.BODY || "";

let nick = title.replace(/^\[account\]\s*/i, "").trim();
if (!nick) nick = ((body.match(/\*\*nick:\*\*\s*(\S+)/i) || [])[1] || "").trim();
nick = nick.replace(/[^A-Za-z0-9_]/g, "");
if (nick.length < 3 || nick.length > 16) { console.log("bad"); process.exit(0); }

let hash = ((body.match(/\*\*hash:\*\*\s*([a-fA-F0-9]{64})/) || [])[1] || "").toLowerCase();
if (hash.length !== 64) { console.log("bad"); process.exit(0); }

const h = crypto.createHash("md5").update("OfflinePlayer:" + nick).digest();
h[6] = (h[6] & 0x0f) | 0x30;
h[8] = (h[8] & 0x3f) | 0x80;
const hx = h.toString("hex");
const uuid = [hx.slice(0,8),hx.slice(8,12),hx.slice(12,16),hx.slice(16,20),hx.slice(20)].join("-");

let db = { updated: "", accounts: [] };
try { db = JSON.parse(fs.readFileSync(FILE, "utf8")); } catch {}
if (!Array.isArray(db.accounts)) db.accounts = [];

if (db.accounts.some(a => String(a.name).toLowerCase() === nick.toLowerCase())) {
  console.log("taken");
  process.exit(0);
}

db.accounts.push({ name: nick, hash, uuid, created: new Date().toISOString().slice(0,10) });
db.accounts.sort((a,b) => a.name.toLowerCase().localeCompare(b.name.toLowerCase()));
db.updated = new Date().toISOString().slice(0,19).replace("T"," ") + " UTC";
fs.writeFileSync(FILE, JSON.stringify(db, null, 2) + "\n");
console.log("added");
