#!/usr/bin/env node
/**
 * Verifies API contract version sync, generated frontend SDK presence, and @daily-schedule/shared subpath exports.
 * Usage: node scripts/guardrails/checks/check-contract-freshness.mjs [--self-test]
 */
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import {
  findGitRoot,
  formatFail,
  isWithinRoot,
  normalizePath,
  parseCliArgs,
} from '../check-runner.mjs';

const UNIT_NAME = 'check-contract-freshness';
const REQUIRED_SDK_FILES = [
  'frontend/src/api/sdk.gen.ts',
  'frontend/src/api/types.gen.ts',
  'frontend/src/api/client.gen.ts',
];
const REQUIRED_SHARED_EXPORTS = [
  ['.', 'packages/shared/src/index.ts'],
  ['./holiday', 'packages/shared/src/holiday/index.ts'],
  ['./pet', 'packages/shared/src/pet/index.ts'],
];

function safeReadUtf8(root, realRoot, relPath) {
  const abs = path.resolve(root, relPath);
  if (!isWithinRoot(abs, root) || !fs.existsSync(abs) || !fs.statSync(abs).isFile()) return null;
  const real = fs.realpathSync(abs);
  if (!isWithinRoot(real, realRoot)) return null;
  return fs.readFileSync(real, 'utf8');
}

function isNonEmptyFile(root, realRoot, relPath) {
  const content = safeReadUtf8(root, realRoot, relPath);
  return content !== null && content.trim().length > 0;
}

export function extractOpenApiVersion(yamlText) {
  const m = String(yamlText).match(/^\s+version:\s*['"]?([\w.-]+)['"]?/m);
  return m ? m[1] : null;
}

export function extractPomProjectVersion(pomXmlText) {
  const withoutParent = String(pomXmlText).replace(/<parent>[\s\S]*?<\/parent>/i, '');
  const m = withoutParent.match(/<version>\s*([^<\s]+)\s*<\/version>/i);
  return m ? m[1].replace(/-SNAPSHOT$/i, '') : null;
}

export function scanContractFreshness(projectRoot, securityRoot = projectRoot) {
  const realRoot = fs.realpathSync(securityRoot);
  const violations = [];
  let checkedCount = 0;

  const openApiRel = 'specs/openapi.yaml';
  const openApiText = safeReadUtf8(projectRoot, realRoot, openApiRel);
  const specVersion = openApiText ? extractOpenApiVersion(openApiText) : null;
  checkedCount += 1;
  if (!specVersion) {
    violations.push({
      ruleId: 'contract-spec-version',
      relPath: normalizePath(openApiRel),
      line: 1,
      anchor: 'openapi-version',
      message: 'Could not extract info.version from specs/openapi.yaml',
      fix: 'Ensure specs/openapi.yaml defines info.version',
    });
  }

  const pomRel = 'backend/pom.xml';
  const pomText = safeReadUtf8(projectRoot, realRoot, pomRel);
  const pomVersion = pomText ? extractPomProjectVersion(pomText) : null;
  checkedCount += 1;
  if (!pomVersion || (specVersion && pomVersion !== specVersion)) {
    violations.push({
      ruleId: 'contract-version-drift',
      relPath: normalizePath(pomRel),
      line: 1,
      anchor: 'pom-version',
      message: `backend/pom.xml version '${pomVersion ?? 'missing'}' != OpenAPI '${specVersion ?? 'missing'}'`,
      fix: `Align backend/pom.xml project <version> with specs/openapi.yaml (${specVersion ?? 'target'})`,
    });
  }

  const pkgRel = 'frontend/package.json';
  const pkgText = safeReadUtf8(projectRoot, realRoot, pkgRel);
  let feVersion = null;
  try {
    feVersion = pkgText ? JSON.parse(pkgText).version ?? null : null;
  } catch {
    feVersion = null;
  }
  checkedCount += 1;
  if (!feVersion || (specVersion && feVersion !== specVersion)) {
    violations.push({
      ruleId: 'contract-version-drift',
      relPath: normalizePath(pkgRel),
      line: 1,
      anchor: 'frontend-version',
      message: `frontend/package.json version '${feVersion ?? 'missing'}' != OpenAPI '${specVersion ?? 'missing'}'`,
      fix: `Align frontend/package.json version with specs/openapi.yaml (${specVersion ?? 'target'})`,
    });
  }

  for (const sdkRel of REQUIRED_SDK_FILES) {
    checkedCount += 1;
    if (!isNonEmptyFile(projectRoot, realRoot, sdkRel)) {
      violations.push({
        ruleId: 'contract-sdk-missing',
        relPath: normalizePath(sdkRel),
        line: 1,
        anchor: `sdk:${sdkRel}`,
        message: `Generated frontend SDK file missing or empty: ${sdkRel}`,
        fix: 'Run `pnpm --filter frontend run generate:api`',
      });
    }
  }

  const sharedPkgRel = 'packages/shared/package.json';
  const sharedPkgText = safeReadUtf8(projectRoot, realRoot, sharedPkgRel);
  let sharedExports = null;
  try {
    sharedExports = sharedPkgText ? JSON.parse(sharedPkgText).exports ?? null : null;
  } catch {
    sharedExports = null;
  }
  for (const [subpath, srcRel] of REQUIRED_SHARED_EXPORTS) {
    checkedCount += 1;
    const hasExport = Boolean(sharedExports && Object.hasOwn(sharedExports, subpath));
    if (!hasExport) {
      violations.push({
        ruleId: 'shared-export-missing',
        relPath: normalizePath(sharedPkgRel),
        line: 1,
        anchor: `export:${subpath}`,
        message: `@daily-schedule/shared missing subpath export '${subpath}'`,
        fix: `Declare '${subpath}' in packages/shared/package.json exports`,
      });
    }
    checkedCount += 1;
    if (!isNonEmptyFile(projectRoot, realRoot, srcRel)) {
      violations.push({
        ruleId: 'shared-entry-missing',
        relPath: normalizePath(srcRel),
        line: 1,
        anchor: `entry:${srcRel}`,
        message: `Shared package source entry missing or empty: ${srcRel}`,
        fix: `Restore ${srcRel}`,
      });
    }
  }

  return { violations, checkedCount };
}

function runSelfTest() {
  const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), 'check-contract-freshness-'));
  try {
    const repo = path.join(tmpDir, 'repo');
    for (const dir of [
      'specs', 'backend', 'frontend/src/api',
      'packages/shared/src/holiday', 'packages/shared/src/pet',
    ]) {
      fs.mkdirSync(path.join(repo, dir), { recursive: true });
    }
    fs.writeFileSync(path.join(repo, 'specs/openapi.yaml'), 'openapi: 3.0.3\ninfo:\n  version: 3.5.1\n', 'utf8');
    fs.writeFileSync(
      path.join(repo, 'backend/pom.xml'),
      '<project><parent><version>3.4.5</version></parent><version>3.5.1-SNAPSHOT</version></project>\n',
      'utf8',
    );
    fs.writeFileSync(path.join(repo, 'frontend/package.json'), '{"name":"frontend","version":"3.5.1"}\n', 'utf8');
    for (const sdkRel of REQUIRED_SDK_FILES) {
      fs.writeFileSync(path.join(repo, sdkRel), 'export const ok = true;\n', 'utf8');
    }
    fs.writeFileSync(
      path.join(repo, 'packages/shared/package.json'),
      JSON.stringify({ name: '@daily-schedule/shared', exports: { '.': {}, './holiday': {}, './pet': {} } }),
      'utf8',
    );
    for (const [, srcRel] of REQUIRED_SHARED_EXPORTS) {
      fs.writeFileSync(path.join(repo, srcRel), 'export {};\n', 'utf8');
    }

    const ok = scanContractFreshness(repo);
    if (ok.violations.length !== 0) {
      throw new Error(`Expected 0 violations on valid repo, got ${JSON.stringify(ok.violations)}`);
    }

    fs.writeFileSync(path.join(repo, 'frontend/package.json'), '{"name":"frontend","version":"3.4.0"}\n', 'utf8');
    fs.unlinkSync(path.join(repo, 'frontend/src/api/sdk.gen.ts'));
    fs.writeFileSync(
      path.join(repo, 'packages/shared/package.json'),
      JSON.stringify({ name: '@daily-schedule/shared', exports: { '.': {} } }),
      'utf8',
    );
    const bad = scanContractFreshness(repo);
    const rules = new Set(bad.violations.map((v) => v.ruleId));
    if (!rules.has('contract-version-drift') || !rules.has('contract-sdk-missing') || !rules.has('shared-export-missing')) {
      throw new Error(`Expected drift/missing rules, got ${JSON.stringify([...rules])}`);
    }

    console.log(`[PASS] ${UNIT_NAME} self-test OK`);
    return 0;
  } catch (err) {
    console.error(`[FAIL] ${UNIT_NAME}-self-test — ${err.message}`);
    return 1;
  } finally {
    fs.rmSync(tmpDir, { recursive: true, force: true });
  }
}

function main() {
  let opts;
  try {
    opts = parseCliArgs(process.argv.slice(2), { allowRunnerFlags: false, allowBaselineFlags: true });
  } catch (err) {
    console.error(`[ERROR] ${err.message}`);
    process.exit(2);
  }
  if (opts.selfTest) process.exit(runSelfTest());

  const guardrailsDir = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
  const projectRoot = path.resolve(guardrailsDir, '..', '..');
  const securityRoot = findGitRoot(guardrailsDir, projectRoot);
  const { violations, checkedCount } = scanContractFreshness(projectRoot, securityRoot);

  for (const v of violations) {
    console.log(formatFail(v.ruleId, v.relPath, v.line, v.message, v.fix));
  }
  if (violations.length > 0) process.exit(1);
  console.log(`[PASS] ${UNIT_NAME} (${checkedCount} items checked)`);
}

if (process.argv[1] && path.basename(process.argv[1]) === 'check-contract-freshness.mjs') main();
