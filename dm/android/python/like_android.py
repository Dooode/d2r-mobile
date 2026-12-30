"""Only in the Mac version of the runtime: hides the modules that Python for Android doesn't have, so that a build on the Mac fails where a handheld would.
Python loads it by itself at every start, because build_runtime.sh installs it under the name usercustomize.py."""
import sys

for name in ('_multiprocessing', '_posixshmem', '_hashlib', '_ssl', '_sqlite3', '_curses', '_dbm', '_scproxy', '_uuid', 'grp', 'readline'):
    sys.modules[name] = None
