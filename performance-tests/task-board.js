import http from 'k6/http';
import { check, sleep } from 'k6';

export const options = {
  stages: [
    { duration: '30s', target: 100 },
    { duration: '2m', target: 100 },
    { duration: '30s', target: 0 },
  ],
  thresholds: {
    http_req_failed: ['rate<0.01'],
    'http_req_duration{endpoint:tasks}': ['p(95)<2000'],
    'http_req_duration{endpoint:board}': ['p(95)<2000'],
  },
};

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
const BEARER_TOKEN = __ENV.BEARER_TOKEN || '';

export default function () {
  const params = {
    headers: {
      Authorization: `Bearer ${BEARER_TOKEN}`,
      Accept: 'application/json',
    },
  };

  const tasksRes = http.get(`${BASE_URL}/api/v1/tasks?page=0&size=50`, {
    ...params,
    tags: { endpoint: 'tasks' },
  });
  check(tasksRes, {
    'tasks list 200': (r) => r.status === 200,
  });

  const boardRes = http.get(`${BASE_URL}/api/v1/board`, {
    ...params,
    tags: { endpoint: 'board' },
  });
  check(boardRes, {
    'board 200': (r) => r.status === 200,
  });

  sleep(1);
}
