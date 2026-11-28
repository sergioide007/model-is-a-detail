const fs = require('fs');
const path = require('path');

const javaDir = path.join(__dirname, '..');
const yml = fs.readFileSync(path.join(javaDir, 'src/main/resources/application.yml'), 'utf8');
const env = Object.fromEntries(
  (fs.existsSync(path.join(javaDir, '..', '.env')) ? fs.readFileSync(path.join(javaDir, '..', '.env'), 'utf8') : '')
    .split(/\r?\n/).filter((l) => l.includes('=')).map((l) => [l.slice(0, l.indexOf('=')), l.slice(l.indexOf('=') + 1).replace(/["\r]/g, '')]));

function modelsOf(provider) {
  const block = yml.split(/\n {4}(?=[\w-]+:\n)/).find((b) => b.startsWith(provider + ':'));
  return [...(block || '').matchAll(/^ {8}(fast|balanced|quality): (\S+)/gm)].map((m) => m[2]);
}

const catalogs = {
  nvidia: async () => {
    const key = env.NVIDIA_API_KEY || env.NVIDEA_API_KEY;
    const r = await fetch('https://integrate.api.nvidia.com/v1/models', { headers: { Authorization: `Bearer ${key}` } });
    return (await r.json()).data.map((m) => m.id);
  },
  gemini: async () => {
    const r = await fetch('https://generativelanguage.googleapis.com/v1beta/models?pageSize=200', { headers: { 'x-goog-api-key': env.GEMINI_API_KEY } });
    return (await r.json()).models.map((m) => m.name.replace('models/', ''));
  },
};

(async () => {
  let missing = 0;
  for (const [provider, load] of Object.entries(catalogs)) {
    try {
      const available = new Set(await load());
      for (const id of new Set(modelsOf(provider))) {
        const ok = available.has(id);
        missing += ok ? 0 : 1;
        console.log(`${ok ? 'OK     ' : 'MISSING'} ${provider.padEnd(7)} ${id}`);
      }
    } catch (failure) {
      missing += 1;
      console.log(`ERROR   ${provider.padEnd(7)} catalogue not readable (${failure.message})`);
    }
  }
  console.log('Listed in the catalogue is not the same as callable: one real call is the only proof.');
  process.exitCode = missing ? 1 : 0;
})();
