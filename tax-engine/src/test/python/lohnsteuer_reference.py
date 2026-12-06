#!/usr/bin/env python3
# Aufruf: python3 lohnsteuer_reference.py  (nur Standardbibliothek)
# Liefert die Erwartungswerte fuer LohnsteuerReferenceTest. Bewusst OHNE Bezug auf die PAP-XML-Dateien.
# Unabhaengige Nachrechnung: Lohnsteuer StKl I, ohne Kinder, LZZ=1 (Jahr), gesetzlich versichert, kinderlos (PVZ=1)
# Tarif § 32a EStG der Jahre, Vorsorgepauschale § 39b Abs. 2 Satz 5 Nr. 3 EStG, Rundungen lt. PAP-Beschreibung.
from decimal import Decimal as D, ROUND_DOWN, ROUND_UP
import math
def fl(x, q='1'): return D(x).quantize(D(q), ROUND_DOWN)
def up(x, q='1'): return D(x).quantize(D(q), ROUND_UP)
Y = {
 '2020':   dict(gfb=9408, z1=14533, z2=57052, z3=270501, a=D('972.87'), b=D('212.02'), c=D('972.79'), d=D('8963.74'), e=D('17078.74'), tbs=D('0.80'), bbgrv=82800, bbgkv=56250, pv=D('0.01525')+D('0.0025'), anp=1000, frei=972, mild=D('0.20'), kvz='1.1', mindest=True, alv=False),
 '2021':   dict(gfb=9744, z1=14754, z2=57919, z3=274613, a=D('995.21'), b=D('208.85'), c=D('950.96'), d=D('9136.63'), e=D('17374.99'), tbs=D('0.84'), bbgrv=85200, bbgkv=58050, pv=D('0.01525')+D('0.0025'), anp=1000, frei=16956, mild=D('0.119'), kvz='1.3', mindest=True, alv=False),
 '2022a':  dict(gfb=9984, z1=14927, z2=58597, z3=277826, a=D('1008.70'), b=D('206.43'), c=D('938.24'), d=D('9267.53'), e=D('17602.28'), tbs=D('0.88'), bbgrv=84600, bbgkv=58050, pv=D('0.01525')+D('0.0035'), anp=1000, frei=16956, mild=D('0.119'), kvz='1.3', mindest=True, alv=False),
 '2022b':  dict(gfb=10347, z1=14927, z2=58597, z3=277826, a=D('1088.67'), b=D('206.43'), c=D('869.32'), d=D('9336.45'), e=D('17671.20'), tbs=D('0.88'), bbgrv=84600, bbgkv=58050, pv=D('0.01525')+D('0.0035'), anp=1200, frei=16956, mild=D('0.119'), kvz='1.3', mindest=True, alv=False),
 '2023':   dict(gfb=10908, z1=16000, z2=62810, z3=277826, a=D('979.18'), b=D('192.59'), c=D('966.53'), d=D('9972.98'), e=D('18307.73'), tbs=D('1.00'), bbgrv=87600, bbgkv=59850, pv=D('0.01525')+D('0.0035'), anp=1230, frei=17543, mild=D('0.119'), kvz='1.6', mindest=True, alv=False),
 '2025':   dict(gfb=12096, z1=17444, z2=68481, z3=277826, a=D('932.30'), b=D('176.64'), c=D('1015.13'), d=D('10911.92'), e=D('19246.67'), tbs=D('1.00'), bbgrv=96600, bbgkv=66150, pv=D('0.018')+D('0.006'), anp=1230, frei=19950, mild=D('0.119'), kvz='2.5', mindest=True, alv=False),
 '2026':   dict(gfb=12348, z1=17800, z2=69879, z3=277826, a=D('914.51'), b=D('173.10'), c=D('1034.87'), d=D('11135.63'), e=D('19470.38'), tbs=D('1.00'), bbgrv=101400, bbgkv=69750, pv=D('0.018')+D('0.006'), anp=1230, frei=20350, mild=D('0.119'), kvz='2.9', mindest=False, alv=True),
}
def tarif(p, x):
    x = D(x)
    if x <= p['gfb']: return D(0)
    if x < p['z1']:
        y = fl((x - p['gfb'])/10000, '0.000001'); return fl((p['a']*y + 1400)*y)
    if x < p['z2']:
        z = fl((x - (p['z1']-1))/10000, '0.000001'); return fl((p['b']*z + 2397)*z + p['c'])
    if x < p['z3']: return fl(x*D('0.42') - p['d'])
    return fl(x*D('0.45') - p['e'])
def lst(year, re4_euro):
    p = Y[year]; re4 = D(re4_euro)
    rv = fl(min(re4, p['bbgrv'])*D('0.093')*p['tbs'], '0.01') if p['tbs']!=1 else fl(min(re4,p['bbgrv'])*D('0.093'), '0.01')
    kvsatz = D(p['kvz'])/2/100 + D('0.07')
    kvpv = fl(min(re4, p['bbgkv'])*(kvsatz + p['pv']), '0.01')
    vsp = up(rv + kvpv)
    if p['mindest']:
        vsp = max(vsp, up(rv + min(fl(re4*D('0.12'),'0.01'), D(1900))))
    if p['alv']:
        av = fl(min(re4, p['bbgrv'])*D('0.013'), '0.01')
        vsp = max(vsp, up(rv + min(av + kvpv, D(1900))))
    zve = re4 - p['anp'] - 36 - vsp
    st = tarif(p, fl(zve))
    soli = D(0)
    if st > p['frei']:
        soli = min(fl(st*D('0.055'), '0.01'), fl((st - p['frei'])*p['mild'], '0.01'))
    return dict(rv=rv, kvpv=kvpv, vsp=vsp, zve=zve, lst=st, soli=soli)
for y in Y:
    r = lst(y, 54000)
    print(y, {k: str(v) for k,v in r.items()}, 'monatlich', fl(r['lst']*100/12)/100)
print('---')
for y in Y:
    print(y, [(re, str(lst(y,re)['lst']), str(lst(y,re)['soli'])) for re in (30000, 90000, 150000)])
