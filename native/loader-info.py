"""Emit the PRoot loader symbol distance without GNU awk-specific strtonum."""
import sys
symbols={}
for line in sys.stdin:
    parts=line.split()
    if len(parts)>=8 and parts[0].endswith(':') and parts[-1] in ('pokedata_workaround','_start'):
        symbols[parts[-1]]=int(parts[1],16)
if set(symbols)!={'pokedata_workaround','_start'}:
    raise SystemExit('Loader symbols missing')
offset=symbols['pokedata_workaround']-symbols['_start']
if offset<0:raise SystemExit('Invalid loader symbol offset')
print('#include <unistd.h>')
print('const ssize_t offset_to_pokedata_workaround='+str(offset)+';')
