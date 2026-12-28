// check.mjs file.js…: is a workflow script written right? It is read as the tool reads it: the meta first, then the rest as the body of an async function.
import fs from 'node:fs'
for (const file of process.argv.slice(2)) {
  const text = fs.readFileSync(file, 'utf8')
  const AsyncFunction = Object.getPrototypeOf(async function () {}).constructor
  try {
    new AsyncFunction('agent', 'parallel', 'pipeline', 'phase', 'log', 'args', 'budget', 'workflow', text.replace(/^export const meta/, 'const meta'))
    console.log(file.split('/').pop(), 'fine', text.length)
  } catch (e) { console.log(file, String(e)) }
}
