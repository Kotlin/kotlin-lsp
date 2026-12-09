import assert from 'node:assert/strict';
import { test } from 'node:test';
import { proxyJvmOptions } from './proxySettings';

test('configures HTTP and HTTPS JVM clients from an HTTP proxy', () => {
  assert.deepEqual(proxyJvmOptions(' http://127.0.0.1:9090 ', undefined, undefined, {}), [
    '-Dhttp.proxyHost=127.0.0.1',
    '-Dhttp.proxyPort=9090',
    '-Dhttps.proxyHost=127.0.0.1',
    '-Dhttps.proxyPort=9090',
  ]);
});

test('uses the proxy scheme default port', () => {
  assert.deepEqual(proxyJvmOptions('https://proxy.example.com', undefined, undefined, {}), [
    '-Dhttp.proxyHost=proxy.example.com',
    '-Dhttp.proxyPort=443',
    '-Dhttps.proxyHost=proxy.example.com',
    '-Dhttps.proxyPort=443',
  ]);
});

test('ignores empty, malformed, and unsupported proxy values', () => {
  assert.deepEqual(proxyJvmOptions('', undefined, ['license.corp'], {}), []);
  assert.deepEqual(proxyJvmOptions('not a URL', undefined, undefined, {}), []);
  assert.deepEqual(proxyJvmOptions('socks5://proxy.example.com', undefined, undefined, {}), []);
});

test('honors disabled VS Code proxy support', () => {
  assert.deepEqual(
    proxyJvmOptions('http://proxy.example.com:3128', 'off', ['license.corp'], {}),
    [],
  );
});

test('passes http.noProxy and NO_PROXY to the JVM as nonProxyHosts', () => {
  const options = proxyJvmOptions(
    'http://proxy.example.com:3128',
    undefined,
    ['license.corp:8080', ' .corp.local ', '*.dev.local'],
    { NO_PROXY: '10.0.0.1,10.0.0.0/8,[::2]:80,2001:DB8::1,10.*,,license.corp' },
  );
  assert.equal(
    options.at(-1),
    '-Dhttp.nonProxyHosts=localhost|127.*|[::1]|license.corp|*.license.corp|corp.local|*.corp.local' +
      '|dev.local|*.dev.local|10.0.0.1|[::2]|[2001:db8::1]|10.*',
  );
});

test('reads lowercase no_proxy', () => {
  const options = proxyJvmOptions('http://proxy.example.com:3128', undefined, undefined, {
    no_proxy: 'corp',
  });
  assert.equal(options.at(-1), '-Dhttp.nonProxyHosts=localhost|127.*|[::1]|corp|*.corp');
});
