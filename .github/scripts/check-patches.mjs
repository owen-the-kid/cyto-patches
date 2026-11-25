// Smoke test for CI: the built bundle must contain every patch this project is supposed to ship.
import { readFileSync } from 'node:fs';

const EXPECTED = [
	'Modern Android support',
	'Remove dead ad and analytics SDKs',
	'Fix purchase crashes',
	'Use the whole screen',
	'Story memories 4 and 5',
	'Hide New World and Facebook cards',
	'HD textures',
	'WAV audio',
	'World 4',
];

const { patches } = JSON.parse(readFileSync(process.argv[2], 'utf8'));
const names = new Set(patches.map((p) => p.name));
const missing = EXPECTED.filter((name) => !names.has(name));
const extra = [...names].filter((name) => !EXPECTED.includes(name));

console.log(`bundle has ${names.size} patches`);
for (const name of extra) console.log(`::warning::patch "${name}" is not in .github/scripts/check-patches.mjs`);
if (missing.length) {
	for (const name of missing) console.log(`::error::patch "${name}" is missing from the built bundle`);
	process.exit(1);
}
console.log('all expected patches are present');
