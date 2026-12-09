/** The JDK default for `http.nonProxyHosts`, kept because setting the property replaces it. */
const JDK_NON_PROXY_HOSTS = ['localhost', '127.*', '[::1]'];

/**
 * Converts VS Code's HTTP proxy settings to the system properties understood by the JDK proxy selector.
 * Explicit JVM options are appended by the caller, so users can override any generated property.
 *
 * Proxy exclusions come from VS Code's `http.noProxy` and the `NO_PROXY` variable, which the JVM does not read.
 * The JDK reads `http.nonProxyHosts` for HTTPS too, so one property covers both.
 */
export function proxyJvmOptions(
  proxy: string | undefined,
  proxySupport: string | undefined,
  noProxy: readonly string[] | undefined,
  env: NodeJS.ProcessEnv,
): string[] {
  if (proxySupport === 'off') return [];
  const value = proxy?.trim();
  if (!value) return [];

  let url: URL;
  try {
    url = new URL(value);
  } catch {
    return [];
  }

  const host = unbracketIpv6Host(url.hostname);
  if (!host) return [];

  if (url.protocol !== 'http:' && url.protocol !== 'https:') return [];
  const port = url.port || (url.protocol === 'https:' ? '443' : '80');
  const options = [
    `-Dhttp.proxyHost=${host}`,
    `-Dhttp.proxyPort=${port}`,
    `-Dhttps.proxyHost=${host}`,
    `-Dhttps.proxyPort=${port}`,
  ];
  const nonProxyHosts = javaNonProxyHosts([
    ...(Array.isArray(noProxy) ? noProxy : []),
    ...(env.NO_PROXY ?? env.no_proxy ?? '').split(','),
  ]);
  if (nonProxyHosts.length > JDK_NON_PROXY_HOSTS.length) {
    options.push(`-Dhttp.nonProxyHosts=${nonProxyHosts.join('|')}`);
  }
  return options;
}

/**
 * Maps `NO_PROXY` entries to JDK patterns. As in curl, a domain also covers its subdomains, and a leading `.` or `*.`
 * means the same. Ports are dropped, because the JDK matches hosts only. CIDR ranges have no JDK pattern and are skipped.
 */
function javaNonProxyHosts(entries: readonly string[]): string[] {
  const patterns = new Set(JDK_NON_PROXY_HOSTS);
  for (const entry of entries) {
    const host = bracketIpv6Host(stripPort(String(entry).trim().toLowerCase()));
    if (!host || host.includes('/') || host.includes('|')) continue;
    const domain = host.replace(/^\*?\./, '');
    if (!domain) continue;
    patterns.add(domain);
    if (!domain.includes('*') && !isIpLiteral(domain)) patterns.add(`*.${domain}`);
  }
  return [...patterns];
}

function stripPort(host: string): string {
  const match = /^(\[[^\]]*\]|[^:]*):\d+$/.exec(host);
  return match ? match[1] : host;
}

/** The JDK matches IPv6 hosts in brackets, as in its default `[::1]`. */
function bracketIpv6Host(host: string): string {
  return host.includes(':') && !host.startsWith('[') ? `[${host}]` : host;
}

function isIpLiteral(host: string): boolean {
  return host.startsWith('[') || /^[\d.]+$/.test(host);
}

function unbracketIpv6Host(host: string): string {
  return host.startsWith('[') && host.endsWith(']') ? host.slice(1, -1) : host;
}
