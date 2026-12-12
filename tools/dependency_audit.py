#!/usr/bin/env python3
"""Audit resolved public Maven GAVs; fail closed on advisory or incomplete response."""
import datetime, json, pathlib, sys, urllib.request

URL = 'https://api.osv.dev/v1/querybatch'

def query_batch(queries):
    request = urllib.request.Request(URL, data=json.dumps({'queries': queries}).encode(), headers={'Content-Type': 'application/json'}, method='POST')
    with urllib.request.urlopen(request, timeout=60) as response:
        return json.load(response)

def audit(coords, query=query_batch):
    if not coords:
        raise ValueError('Empty dependency inventory')
    findings = []
    for start in range(0, len(coords), 50):
        batch = coords[start:start+50]
        queries = [{'package': {'ecosystem': 'Maven', 'name': f'{g}:{a}'}, 'version': v} for g,a,v in batch]
        pending = list(zip(batch, queries))
        for page in range(20):
            if not pending: break
            response = query([q for _,q in pending])
            results = response['results']
            if not isinstance(results, list) or len(results) != len(pending):
                raise ValueError('Incomplete OSV batch response')
            next_pending = []
            for (coord, q), result in zip(pending, results):
                if not isinstance(result, dict) or set(result) - {'vulns', 'next_page_token'}:
                    raise ValueError('Unexpected OSV result format')
                vulns = result.get('vulns', [])
                if not isinstance(vulns, list): raise ValueError('Invalid vulnerabilities list')
                for vuln in vulns:
                    if not isinstance(vuln.get('id'), str) or not vuln['id']: raise ValueError('Missing advisory ID')
                    findings.append({'coordinate': ':'.join(coord), 'id': vuln['id']})
                if result.get('next_page_token'):
                    next_pending.append((coord, {**q, 'page_token': result['next_page_token']}))
            pending = next_pending
        if pending: raise ValueError('OSV pagination limit exceeded')
    return findings

def main():
    inventory, output = map(pathlib.Path, sys.argv[1:])
    report = {'date_utc': datetime.datetime.now(datetime.timezone.utc).isoformat(), 'source': URL, 'scope': 'Resolved Maven components in listed app compile/runtime/test configurations and root/app buildscript classpaths', 'status': 'ERROR'}
    try:
        rows = [tuple(line.split('\t')) for line in inventory.read_text().splitlines() if line.strip()]
        if any(len(row) != 4 or not all(row) for row in rows): raise ValueError('Invalid inventory row')
        coords = sorted(set(row[1:] for row in rows))
        report['configuration_names'] = sorted(set(row[0] for row in rows))
        report['package_count'] = len(coords)
        report['findings'] = audit(coords)
        report['status'] = 'FINDINGS' if report['findings'] else 'NO_KNOWN_OSV_FINDINGS'
    except Exception as exc:
        report['error'] = str(exc)
    output.write_text(json.dumps(report, indent=2) + '\n')
    print(report['status'], 'package count:', report.get('package_count', 'unknown'))
    for finding in report.get('findings', []):
        print(f"{finding['coordinate']} {finding['id']}")
    if report.get('error'):
        print("Audit error:", report['error'])
    return 0 if report['status'] == 'NO_KNOWN_OSV_FINDINGS' else 1

if __name__ == '__main__':
    sys.exit(main())
