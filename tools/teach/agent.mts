import fs from 'fs'; import os from 'os';
const saPath = os.homedir() + '/.naje/sa.json';
const sa = JSON.parse(fs.readFileSync(saPath, 'utf8'));
process.env.NAJE_USE_VERTEX_AI = 'true'; process.env.GOOGLE_APPLICATION_CREDENTIALS = saPath; process.env.GOOGLE_CLOUD_PROJECT = sa.project_id;
const { processAgentChatTurn } = await import('/workspace/naje-qv/src/lib/agentPlanner.ts');
const cases: string[] = JSON.parse(fs.readFileSync(process.argv[2] || 'agent_cases.json', 'utf8'));
for (const c of cases) {
  const t0 = Date.now();
  const r: any = await processAgentChatTurn([{ role: 'user', content: c }], {}, {}, null).catch((e: any) => ({ error: String(e?.message || e) }));
  const kind = r.type || r.kind || Object.keys(r).join(',');
  console.log('=== ' + c + `  (${Date.now() - t0}ms) → ` + kind);
  const tools = (r.proposal?.steps || []).flatMap((s: any) => (s.tools || []).map((t: any) => t.name)); console.log(tools.length ? 'TOOLS: ' + tools.join(', ') : JSON.stringify(r).slice(0, 600));
}
