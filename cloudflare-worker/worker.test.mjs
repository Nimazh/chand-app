import assert from "node:assert/strict";
import { afterEach, test } from "node:test";
import worker from "./worker.js";

const originalFetch = globalThis.fetch;
afterEach(() => {
  globalThis.fetch = originalFetch;
});

function fakeDatabase() {
  const writes = [];
  const db = {
    writes,
    reads: 0,
    prepare(sql) {
      return {
        bind(...values) {
          return { sql, values };
        },
        async all() {
          db.reads += 1;
          return { results: writes.map(({ values }) => ({ id: values[0], price_toman: values[1] })) };
        },
      };
    },
    async batch(statements) {
      writes.push(...statements);
    },
  };
  return db;
}

test("scheduled refresh saves all three rial quotes as toman and the API serves them", async () => {
  globalThis.fetch = async () => Response.json({
    current: {
      price_dollar_rl: { p: "1,000,000" },
      "crypto-tether-irr": { p: "980,000" },
      geram18: { p: "75,000,000" },
    },
  });
  const DB = fakeDatabase();

  await worker.scheduled(null, { DB });
  const response = await worker.fetch(new Request("https://example.test/api/prices"), { DB });

  assert.equal(response.status, 200);
  assert.deepEqual((await response.json()).prices, [
    { id: "usd", price_toman: 100000 },
    { id: "usdt", price_toman: 98000 },
    { id: "gold18", price_toman: 7500000 },
  ]);
});

test("invalid source data never partially overwrites saved prices", async () => {
  globalThis.fetch = async () => Response.json({ current: { price_dollar_rl: { p: "1,000,000" } } });
  const DB = fakeDatabase();

  await assert.rejects(() => worker.scheduled(null, { DB }), /Invalid usdt price/);
  assert.equal(DB.writes.length, 0);
});

test("repeat requests within 30 seconds reuse one database read, and a refresh replaces it", async () => {
  let quote = "1,000,000";
  globalThis.fetch = async () => Response.json({
    current: {
      price_dollar_rl: { p: quote },
      "crypto-tether-irr": { p: "980,000" },
      geram18: { p: "75,000,000" },
    },
  });
  const DB = fakeDatabase();
  await worker.scheduled(null, { DB });

  const first = await worker.fetch(new Request("https://example.test/api/prices"), { DB });
  await worker.fetch(new Request("https://example.test/api/prices"), { DB });
  assert.equal(DB.reads, 1);
  assert.equal(first.headers.get("Cache-Control"), "public, max-age=30");

  quote = "1,010,000";
  await worker.scheduled(null, { DB });
  const after = await worker.fetch(new Request("https://example.test/api/prices"), { DB });
  assert.equal(DB.reads, 2);
  assert.ok((await after.json()).prices.some((p) => p.price_toman === 101000));
});
