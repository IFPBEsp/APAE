import { existsSync, readFileSync } from "node:fs";
import { resolve } from "node:path";

import { defineConfig, devices } from "@playwright/test";

const localEnvPath = resolve(__dirname, ".env.e2e");

if (existsSync(localEnvPath)) {
  for (const line of readFileSync(localEnvPath, "utf8").split(/\r?\n/)) {
    const match = line.match(/^\s*([A-Z0-9_]+)\s*=\s*(.*)\s*$/);
    if (match && process.env[match[1]] === undefined) {
      process.env[match[1]] = match[2].replace(/^['"]|['"]$/g, "");
    }
  }
}

const baseURL = process.env.E2E_BASE_URL ?? "http://localhost:3000/apae-geral";
const apiURL = process.env.E2E_API_URL ?? "http://localhost:8090/apae-geral/api";

function isLocalUrl(value: string): boolean {
  try {
    const { hostname } = new URL(value);
    return hostname === "localhost" || hostname === "127.0.0.1";
  } catch {
    return false;
  }
}

function assertSafeE2EEnvironment(): void {
  const remoteUrls = [baseURL, apiURL].filter((url) => !isLocalUrl(url));

  if (remoteUrls.length > 0 && process.env.E2E_ALLOW_REMOTE !== "true") {
    throw new Error(
      "Execução E2E bloqueada: E2E_BASE_URL e E2E_API_URL devem usar localhost ou 127.0.0.1. " +
        "Para autorizar conscientemente um ambiente remoto, defina E2E_ALLOW_REMOTE=true.",
    );
  }
}

assertSafeE2EEnvironment();

export default defineConfig({
  testDir: "./tests/e2e",
  reporter: [["html", { open: "never" }]],
  use: {
    baseURL,
    trace: "on-first-retry",
  },
  projects: [
    {
      name: "setup",
      testMatch: /.*\.setup\.ts/,
    },
    {
      name: "chromium",
      dependencies: ["setup"],
      testIgnore: /.*\.setup\.ts/,
      use: {
        ...devices["Desktop Chrome"],
        viewport: { width: 1280, height: 720 },
        storageState: "tests/e2e/.auth/apae-geral.json",
      },
    },
  ],
});

export { apiURL, assertSafeE2EEnvironment };
