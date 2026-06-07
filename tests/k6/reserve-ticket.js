import http from 'k6/http';
import { check } from 'k6';
import exec from 'k6/execution';
import { Counter } from 'k6/metrics';

http.setResponseCallback(http.expectedStatuses({ min: 200, max: 299 }, 409, 429));

const successfulReservations = new Counter('successful_reservations');

export const options = {
  vus: 100,
  duration: '30s',
  thresholds: {
    http_req_failed: ['rate<0.20'],
    http_req_duration: ['p(95)<800'],
    successful_reservations: ['count>0'],
  },
};

const BASE_URL = (__ENV.BASE_URL || 'http://localhost:8088').replace(/\/+$/, '');
const TOKEN = __ENV.TOKEN;
const TRIP_ID = Number(__ENV.TRIP_ID || '1');

export function setup() {
  if (!TOKEN) {
    throw new Error('TOKEN env var is required');
  }
}

export default function () {
  const idempotencyKey = [
    'k6',
    exec.scenario.iterationInTest,
    __VU,
    Date.now(),
    Math.random().toString(16).slice(2),
  ].join('-');

  const response = http.post(
    `${BASE_URL}/api/reservations`,
    JSON.stringify({
      tripId: TRIP_ID,
      idempotencyKey,
    }),
    {
      headers: {
        Authorization: `Bearer ${TOKEN}`,
        'Content-Type': 'application/json',
      },
      tags: {
        name: 'POST /api/reservations',
      },
    },
  );

  check(response, {
    'status is expected under contention': (res) => [200, 409, 429].includes(res.status),
  });
  if (response.status >= 200 && response.status < 300) {
    successfulReservations.add(1);
  }
}
