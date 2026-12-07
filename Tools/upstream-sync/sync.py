#!/usr/bin/env python3
"""Rename-aware 3-way merge of an upstream repo into this fork.

  python3 Tools/upstream-sync/sync.py --remote upstream --base <old upstream ref> --target <new upstream ref> [--apply]

What it does
  1. Exports the OLD (base) and NEW (target) upstream trees.
  2. Applies rename.rules to both (file paths and text contents), so upstream text such as
     "Nekogram" becomes "Kurogram" exactly like our own rename did.
  3. For every file, merges  ours(HEAD) / renamed base / renamed target  with `git merge-file`.
  Without --apply nothing in the working tree changes; it only prints a report.
  With --apply clean merges are written, and conflicts are written with <<<<<<< markers.
"""
import argparse, io, os, subprocess, sys, tempfile, shutil

HERE = os.path.dirname(os.path.abspath(__file__))

KEEP = []

def load_rules():
    rules = []
    for l in open(os.path.join(HERE, 'rename.rules'), encoding='utf-8'):
        l = l.strip()
        if l.startswith('keep '):
            KEEP.append(l[5:].strip())
        elif l and not l.startswith('#') and '=>' in l:
            a, b = [t.strip() for t in l.split('=>', 1)]
            rules.append((a, b))
    return rules

def load_skip():
    return [l.strip() for l in open(os.path.join(HERE, 'skip.txt'), encoding='utf-8') if l.strip() and not l.startswith('#')]

def rn(s, rules):
    # names listed with "keep" (external names we do not rename) are masked while the rules run
    for i, k in enumerate(KEEP):
        s = s.replace(k, '\x00KEEP%d\x00' % i)
    for a, b in rules:
        s = s.replace(a, b)
    for i, k in enumerate(KEEP):
        s = s.replace('\x00KEEP%d\x00' % i, k)
    return s

def export(root, ref, out, rules):
    """git archive <ref> -> out/, with renamed paths and contents. Returns {renamed_path: abs}"""
    tmp = tempfile.mkdtemp()
    subprocess.run('git archive %s | tar -x -C %s' % (ref, tmp), shell=True, cwd=root, check=True)
    files = {}
    for dp, dn, fn in os.walk(tmp):
        for f in fn:
            src = os.path.join(dp, f)
            rel = os.path.relpath(src, tmp)
            new = rn(rel, rules)
            dst = os.path.join(out, new)
            os.makedirs(os.path.dirname(dst), exist_ok=True)
            data = open(src, 'rb').read()
            try:
                text = data.decode('utf-8')
                data = rn(text, rules).encode('utf-8')
            except UnicodeDecodeError:
                pass
            open(dst, 'wb').write(data)
            files[new.replace(os.sep, '/')] = dst
    shutil.rmtree(tmp)
    return files

def ours(root, path):
    r = subprocess.run(['git', 'show', 'HEAD:' + path], cwd=root, capture_output=True)
    return r.stdout if r.returncode == 0 else None

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--remote', default='upstream')
    ap.add_argument('--base', required=True)
    ap.add_argument('--target', required=True)
    ap.add_argument('--apply', action='store_true')
    ap.add_argument('--only', action='append', default=[], help='only these path prefixes (ignores skip.txt); repeatable')
    ap.add_argument('--only-deletions', action='store_true', help='only handle files upstream deleted (safe to run again after a merge)')
    a = ap.parse_args()
    root = subprocess.run(['git', 'rev-parse', '--show-toplevel'], capture_output=True, text=True, check=True).stdout.strip()
    rules, skip = load_rules(), load_skip()
    work = tempfile.mkdtemp()
    B = export(root, a.base, os.path.join(work, 'base'), rules)
    T = export(root, a.target, os.path.join(work, 'target'), rules)
    stats = dict(same=0, clean=0, conflict=0, added=0, deleted_upstream=0, kept_ours=0, skipped=0)
    conflicts = []
    for path in sorted(set(B) | set(T)):
        if a.only:
            if not any(path.startswith(p) for p in a.only):
                continue
        elif any(path.startswith(s) for s in skip):
            stats['skipped'] += 1
            continue
        b = open(B[path], 'rb').read() if path in B else None
        t = open(T[path], 'rb').read() if path in T else None
        o = ours(root, path)
        if b == t:
            stats['same'] += 1
            continue  # upstream did not change this file
        dst = os.path.join(root, path)
        if o is None:
            if a.only_deletions:
                continue
            if t is not None and b is None:
                stats['added'] += 1
                if a.apply:
                    os.makedirs(os.path.dirname(dst), exist_ok=True)
                    open(dst, 'wb').write(t)
            else:
                stats['kept_ours'] += 1  # we removed it on purpose
            continue
        if t is None:  # upstream deleted it
            if o == b:  # we never changed it: delete it too
                stats['deleted_upstream'] += 1
                if a.apply:
                    os.remove(dst)
            else:
                stats['conflict'] += 1
                conflicts.append(path + '  (deleted upstream but we changed it)')
            continue
        if a.only_deletions:
            continue
        if o == t:
            stats['same'] += 1
            continue
        if o == b:
            stats['clean'] += 1
            if a.apply:
                open(dst, 'wb').write(t)
            continue
        try:
            for blob in (o, b, t):
                blob.decode('utf-8')
        except UnicodeDecodeError:
            stats['conflict'] += 1
            conflicts.append(path + '  (binary changed on both sides)')
            continue
        fo, fb, ft = [os.path.join(work, n) for n in ('o', 'b', 't')]
        for f, blob in ((fo, o), (fb, b), (ft, t)):
            open(f, 'wb').write(blob)
        r = subprocess.run(['git', 'merge-file', '-p', '-L', 'ours', '-L', 'base', '-L', 'upstream', fo, fb, ft], capture_output=True)
        if r.returncode < 0 or r.returncode > 127:
            conflicts.append(path + '  (merge-file failed)')
            continue
        if r.returncode == 0:
            stats['clean'] += 1
        else:
            stats['conflict'] += 1
            conflicts.append('%s  (%d conflict hunks)' % (path, r.returncode))
        if a.apply:
            open(dst, 'wb').write(r.stdout)
    shutil.rmtree(work)
    print(stats)
    print('\n'.join(conflicts))
    if not a.apply:
        print('\n(dry run - nothing written; add --apply to write the result)')

main()
