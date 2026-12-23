# SPDX-License-Identifier: Apache-2.0
"""Cube recipes in Minecraft part space, +Y down, front -Z. One unit is a skin pixel."""
from mesh import Mesh,SIDES

# casing / edge / chassis / signal / shoulder / visor
SUITS=[('carbon','graphite','joint','jade','carbon','lens'),
       ('ivory','white','deep','sky','white','ink'),
       ('deep','gold','void','ice','deep','phase')]

def head(m,t):
    a,r,f,l,b,g=SUITS[t]
    c=m.cube
    m.use('helmet',1,2,'head')
    c('H01 seal',0,-4,0,9.19,9.21,9.25,f,skin={'up':a,'south':a+':bolt','down':'weave'})
    c('H02 cap',0,-8.42,-.05,9.5,1.25,9.5,a,skin={'up':a+':cap' if t==0 else a+':register','south':r})
    c('H03 nape',0,-2.67,4.66,6.5,3,1,f,skin={'south':'rib'})
    c('H04 rear clasp',0,-5.59,4.79,3,4,1,'graphite' if not t else f,skin={'south':g+':key'})
    for s,_ in SIDES:
        m.use('helmet',s,2,'head')
        c('H06 band',3.34,-5.91,4.63,3,3.5,1,a,skin={'south':a+':register'})
        c('H07 neck stop',3.71,-2.38,4.58,2,3,1,b,skin={'south':f+':vent'})
        c('H08 jack',4.72,-4.27,.52,1,5,4,a,skin={'east':f+':bolt'})
        c('H09 receiver',5.27,-4.56,.53,.5,3,3,r if not t else b,skin={'east':g+':pulse'})
        c('H11 side guard',4.53,-2.15,-2.4,1,4,4.5,a,skin={'east':a+':stair'})
        if t==0:
            c('H12 intake',4.58,-6.51,.02,.75,1.5,8,'joint',skin={'east':'graphite:vents'})
        elif t==1:
            c('H12 ray',4.71,-6.06,-2.35,.5,1.25,5,'ink',skin={'east':'wave'})
            c('H13 ray slot',5.02,-5.95,-2.66,.25,.5,4,l)
            c('H14 temple',4.66,-6.49,2.53,1,3,4,b)
        else:
            c('H12 diadem socket',4.89,-6.22,1.63,1,3.5,3.5,'indigo',skin={'east':'gold'})
            c('H13 rear vane',5.04,-8.47,2.59,1,5.5,2,'deep',(-15,0,0),{'up':'sun','north':'gold'})
            c('H14 fore vane',5.06,-8.19,.84,1.25,4,1,'gold',(-15,0,0),{'east':'ivory'})
            c('H15 crown index',2.9,-9.14,0,1,.25,9,'gold',skin={'up':'deep'})
    # Recessed rails align with the quantum optics.
    for s,_ in SIDES:
        m.use('helmet',s,2,'head')
        if t==1:
            c('H16 refractor seat',2.89,-9.07,.21,1,.5,7,'ash',skin={'up':'ivory:mark'})
        if t==2:
            c('H16 eclipse rib',1.36,-9.09,-1.13,1,.25,6,'indigo',skin={'north':'gold','up':'deep:register'})
    # Separate face lock. The lower filter, cheek flanges and optics ride the same latch.
    m.use('helmet',1,1,'head')
    c('V01 glass',0,-4.54,-4.72,9.5,5.5,1,g,skin={'down':f})
    if t==0:
        c('V02 brow',0,-7.2,-4.68,10,2.5,1.25,'carbon',skin={'north':'carbon:brow','up':'graphite'})
        c('V03 bridge',0,-5.63,-5.29,1,3,.75,'joint',skin={'north':'graphite'})
        # A continuous shell under the optics. The centre ridge follows the
        # bridge vertically, leaving both corners free for the cheek intakes.
        c('V04 sealed mask',0,-1.855,-5.15,4.76,4.35,1.26,'carbon',skin={'north':'carbon:veil','down':'joint'})
        c('V05 centre fold',0,-3.06,-5.53,1.04,1.91,.50,'graphite',(10,0,0),{'down':'joint'})
    if t==1:
        c('V02 slit',0,-4.52,-5.24,1,6,.5,l,skin={'north':'ice'})
        c('V03 chin',0,-.52,-4.98,6,1.5,1,'ash',skin={'north':'ivory:jaw'})
        c('V04 brow stop',0,-7.89,-4.92,2,2,1,'deep')
    if t==2:
        c('V02 threshold',0,-7.6,-4.8,8.5,2.5,1,'deep',skin={'north':'deep:stripe'})
        c('V03 sight case',0,-4.79,-5.21,4,4.5,.5,'gold',skin={'north':'gold:loop'})
        c('V04 shutter',0,-4.78,-5.48,3,3.5,.5,'void')
        c('V05 aperture',0,-4.78,-5.74,1.25,3,.25,l)
        c('V06 iris',0,-4.78,-5.85,.75,1,.25,'ink')
        c('V07 chin',0,-1.28,-5.04,4,2.5,1.25,'deep',skin={'north':'deep:jaw','down':'gold'})
    for s,_ in SIDES:
        m.use('helmet',s,1,'head')
        if t==0:
            c('V10 optic band',2.50,-4.83,-5.19,4,1,.5,'jade')
            c('V11 optic return',4,-5.83,-5.19,1,1,.5,'jade',skin={'down':None})
            c('V13 cheek',3.56,-2.15,-4.81,2.5,3.5,1.5,'graphite',skin={'north':'graphite:cheek','down':'joint'})
        if t==1:
            c('V10 prism',2.91,-7.23,-4.89,4,3.5,1.25,b,skin={'north':'ivory:stair'})
            c('V11 collimator',2.91,-5.11,-5.24,3.5,.5,.5,l)
            c('V12 cheek',3.43,-2.18,-4.88,3,4,1.5,a,skin={'north':'ivory:register'})
            c('V13 inner cheek',1.63,-1.96,-5.18,1,2.5,1,b)
            c('V14 baffle',4.12,-3.92,-5.54,1.5,2,.5,'white')
        if t==2:
            c('V10 temple',3.5,-7.02,-4.97,3,3,1.25,'indigo',skin={'north':'deep:stair','down':'gold'})
            c('V11 horizon',3.43,-4.73,-5.24,3,.75,.25,'ice')
            c('V12 jaw blade',3.42,-2.19,-5.01,3,4,1,'deep',skin={'north':'deep:stair','down':'gold'})
            c('V13 eye return',2.78,-2.35,-5.62,1,2.5,.5,'ivory')
            c('V14 brow key',1.26,-7.24,-5.42,1,3,.5,'gold')

    if t==0:
        # Keep the vents below the cheekbone, inside the original depth.
        # Append them after both lenses so the optical elements keep their IDs.
        for s,_ in SIDES:
            m.use('helmet',s,1,'head')
            c('V14 intake bed',3.58,-1.50,-5.53,2.09,1.75,.22,'joint',skin={'up':'carbon','down':'joint'})
            for i in range(3):
                c('V15 vertical vane',2.91+i*.66,-1.67+.15*i,-5.66,.32,1.51-.22*i,.22,
                  'carbon',skin={'up':'graphite','down':'joint'})

def torso(m,t):
    a,r,f,l,b,g=SUITS[t]
    c=m.cube
    m.use('chestplate',1,1,'body')
    c('T01 weave',0,6,0,8.68,12.73,4.82,'weave',skin={'down':f,'up':f})
    c('T02 clavicle',0,1.66,-.15,9,3.5,5,f,skin={'north':a,'up':b})
    c('T03 abdominal seal',0,7.6,-2.43,6,5,.75,f,skin={'north':'rib'})
    c('T04 harness',0,10.92,0,9,2,5,'seal',skin={'south':'dark:bolt'})
    c('T05 buckle',0,10.87,-2.87,3,1.5,1,'alloy' if t==0 else b,skin={'north':a+':jaw'})
    c('T06 belt key',0,10.84,-3.41,1,.5,.25,r)
    if t==0:
        c('T07 power bridge',0,3.78,-2.91,3,4,1.5,'carbon',skin={'north':'cell'})
        c('T08 lattice',0,3.89,-3.71,1.5,2,.5,l)
        for j in range(2):
            c('T09 abdominal scale',0,6.8+1.62*j,-2.88,4.5-j*.5,1.25,.75,'dark',skin={'down':'seal','north':'dark:cell'})
    elif t==1:
        c('T07 interferometer',0,4.27,-3.01,2.5,6.5,1,'ink',skin={'north':'wave'})
        c('T08 vertical slit',0,4.31,-3.66,1,4,.5,l)
        c('T09 compressor',0,8.63,-2.91,3,1.5,1,a)
    else:
        c('T07 field casing',0,4.42,-3.06,3.5,6.5,1.25,'gold',skin={'north':'gold:loop'})
        c('T08 field cage',0,4.32,-3.79,2.5,6,.5,'void')
        c('T09 field gap',0,4.15,-4.07,1,4,.5,l)
        c('T10 field gate',0,4.15,-4.28,.5,2,.25,'ink')
    for s,_ in SIDES:
        m.use('chestplate',s,1,'body')
        if t==0:
            c('T11 rib',2.97,3.44,-2.86,3.5,4.5,1.5,a,skin={'north':'carbon:ribplate','down':'joint'})
            c('T12 ridge',2.92,1.35,-3.14,4,1.5,1.5,'graphite',skin={'up':'graphite'})
            c('T13 cell bank',2.92,4.18,-3.74,2,1,.5,'cell',skin={'north':'jade'})
            c('T14 lower rib',3.49,6.83,-2.43,2,3,1.5,'joint',skin={'north':'graphite:stair'})
        elif t==1:
            c('T11 optical slab',2.86,2.63,-2.82,4,5,1.5,'ivory',skin={'north':'ivory:register','up':'white'})
            c('T12 return',2.32,5.31,-2.89,2.5,2,1.25,'white',skin={'down':'sky'})
            c('T13 floating rib',3.58,7.32,-2.39,1.5,3,1.5,'ash')
        else:
            c('T11 collar',3.08,1.81,-2.96,4,3.5,1.5,'ivory',skin={'north':'white:register','down':'gold'})
            c('T12 load path',2.46,4.04,-3.01,1.5,2,1.5,'ivory',skin={'down':'gold'})
            c('T13 mantle',3.64,4.72,-2.75,2,3.5,1.25,'indigo')
            c('T14 side section',2.73,7.48,-2.86,1.5,3.5,1,'deep',skin={'north':'deep:register','down':'gold'})
        c('T15 belt carrier',3.44,10.93,-2.6,2,2,1,b,skin={'north':a+':bolt','up':r})
    m.use('chestplate',1,2,'body')
    c('B01 backpack spar',0,4.76,2.81,7.34,8.76,1.69,f,skin={'south':'rib'})
    c('B02 spine',0,5.21,3.93,1.84,9.88,1.02,a,skin={'south':f})
    c('B03 relay',0,4.84,4.46,1.5,7,.5,f,skin={'south':g+':relay'})
    c('B04 core socket',0,9.86,3.11,3.28,2.89,1.72,'dark',skin={'south':'dark:bolt','down':f})
    for s,_ in SIDES:
        m.use('chestplate',s,2,'body')
        c('B05 shoulder bridge',2.68,1.91,3.45,3.12,3.49,1.51,a,skin={'south':b+':register','up':r})
        c('B06 conduit',2.63,6.42,3.27,2.19,5.8,1.57,'dark',skin={'south':'rib'})
        if t==0:
            for i in range(3):
                c('B07 heat exchanger',2.76,3.25+i*1.64,4.12,3.21-i*.26,1.12,.97,'dark',(-9,0,0),
                  {'up':'graphite','south':'graphite' if not i else 'fibre'})
            c('B08 manifold',2.84,8.16,4.01,1.83,1.91,.91,'joint',skin={'south':'graphite:vent'})
        if t==2:
            c('B07 outboard yoke',5.23,1.57,4.25,1.52,6.74,1.72,'deep',(0,0,12),{'south':'indigo','up':'gold'})
            c('B08 yoke return',5.69,-.67,4.19,1.63,2.64,1.83,'gold',(0,0,12),{'south':'white'})


def arms(m,t):
    a,r,f,l,b,g=SUITS[t]
    c=m.cube
    for s,name in SIDES:
        m.use('chestplate',s,0,name+'_arm')
        # Three flush sleeve sections. Remove the two internal end faces per joint.
        top=c('A01 biceps',1,.46,0,4.71,5.66,4.71,'weave',skin={'down':None})
        mid=c('A02 elbow',1,3.94,0,4.71,1.3,4.71,'rib',skin={'up':None,'down':None})
        base=c('A03 gauntlet',1,6.16,0,4.71,3.14,4.71,f,skin={'up':None})
        m.seam(top,mid)
        m.seam(mid,base)
        c('A04 socket',1.38,-.49,0,5.5,4,5,a,skin={'north':'carbon:epaulette' if not t else a+':register','south':a+':bolt','down':f})
        if not t:
            c('A05 cap',1.43,-2.08,0,5.5,1.5,5.5,'dark',skin={'up':'dark:bolt','south':'graphite'})
            c('A06 segmented sleeve',3.98,.18,-.13,1.25,3.5,5.5,'graphite',skin={'east':'carbon:shoulder','down':'joint','north':'malachite:tag'})
            c('A08 rear filter',1.11,.14,2.69,3.5,1.5,.5,'dark',skin={'south':'rib'})
        elif t==1:
            c('A05 raised cap',1.21,-2.11,0,5,1,5.5,'white',skin={'north':'ash','up':'white'})
            c('A06 pressure plate',3.84,-.13,-.32,1.25,4,4.5,a,skin={'east':'white:stair'})
            c('A07 guide',2.09,.76,-2.71,4,.75,.25,'sky')
        else:
            c('A05 shoulder rail',1.375,-2.06,-.16,5,1.5,5.5,b,skin={'up':'indigo','north':'deep'})
            c('A06 heavy cap',4.46,-.6,-.04,1.5,4.5,6,'gold',skin={'east':'deep:bolt','up':'ivory'})
            c('A07 pauldron',2.08,-.14,-2.74,3.5,1.5,.5,'ivory',skin={'down':'gold'})
            c('A08 rear heat sink',2.22,-.04,2.7,3.5,2,.5,'deep',skin={'south':'rib','up':'gold'})
        c('A09 elbow stop',1.24,3.88,2.38,4,2,1,'dark',skin={'south':'alloy'})
        c('A10 upper cuff',1.06,5.06,.04,5,1,5,r if t!=1 else b,skin={'down':f})
        c('A11 vambrace',1.5,6.16,-2.35,4,3,1,a,skin={'north':a+':pulse'})
        c('A12 instrument',3.55,6.11,.12,1,3,5,b,skin={'east':g+(':meter' if s<0 else ':pulse'),'south':r})
        c('A14 inside pad',.98,6.45,2.41,4,2,.75,a,skin={'south':a+':register'})
        m.use('chestplate',s,0,name+'_hand')
        c('G01 grip',1,9.02,0,4.69,2.64,4.69,'weave',skin={'down':'tire:tread','north':'filter','west':'fibre'})
        c('G02 metacarpals',3.36,8.97,.22,1,2.5,4,a,skin={'east':a+':register','up':'alloy'})
        c('G03 knuckle',1.6,9.39,-2.37,3.5,1.5,.5,b if t else 'dark',skin={'north':f+':jaw'})
        if t:
            c('G05 palm driver',3.72,8.73,.34,.25,1,2.5,f,skin={'east':g})
            c('G06 palm contact',3.86,8.73,.34,.25,.5,1,l)
        c('G04 heel of hand',1.03,8.34,2.36,4.5,1,.5,'alloy',skin={'south':f})

def legs(m,t):
    a,r,f,l,b,g=SUITS[t]
    c=m.cube
    for s,name in SIDES:
        leg=name+'_leg'
        m.use('leggings',s,0,leg)
        c('L01 trouser',0,3.17,0,4.69,7.04,4.71,'weave')
        c('L02 belt',.12,.84,.03,5,2,5,f)
        c('L03 upper leg',.26,2.36,-2.46,4,3.5,1,a,skin={'north':'carbon:thigh' if t==0 else a+':register','down':f})
        c('L04 latch',.48,2.13,2.43,3.5,4,1,a,skin={'south':a+':bolt','up':r})
        c('L05 bearing',2.33,5.38,0,1,2.5,3.5,'dark',skin={'east':'alloy'})
        c('L06 hamstring',.19,5.38,2.29,4.5,2,.5,'rib')
        if t==0:
            c('L07 iliac pad',2.39,2.04,0,1,3.5,5,'fibre',skin={'east':'dark:stripe','up':'graphite'})
            c('L08 kneecap',.19,5.65,-2.71,3.5,2.5,1.5,'dark',skin={'north':'carbon:knee','up':'graphite'})
            c('L09 retainer',1.76,5.87,-2.96,1,2,1.5,'graphite',skin={'north':'malachite:tag'})
        elif t==1:
            c('L07 iliac pad',2.39,2.02,0,1,4,4,b,skin={'east':'ivory:stripe','down':'ash'})
            c('L08 kneecap',.09,5.89,-2.62,4,2.5,1.5,'ash',skin={'north':'ivory','up':'white'})
            c('L09 sensor',.11,5.44,-3.37,1.5,.75,.25,l)
        else:
            c('L07 runner',2.58,2.37,0,1,4.5,5,'indigo',skin={'east':'deep:stair','north':'gold'})
            c('L08 kneecap',.22,5.51,-2.64,4,3,1.5,'gold',skin={'north':'deep:bolt','up':'ivory'})
            c('L09 knee stop',.19,5.98,-3.39,1.5,2.5,.5,'ivory',skin={'down':l})
        m.use('boots',s,0,leg)
        cuff=c('F01 calf',.04,8.24,0,4.82,3.88,4.83,f,skin={'down':None})
        ankle=c('F02 ankle',.04,11.28,0,4.82,2.2,4.83,'dark',skin={'up':None,'down':'tire'})
        m.seam(cuff,ankle)
        c('F03 sole',.17,12.03,-.98,4.73,.84,7.53,'tire',skin={'down':'dark:tread','north':f})
        c('F04 toe box',.17,11.05,-3.03,4.5,1.25,3,a,skin={'north':a+':register','up':b})
        c('F05 instep',.17,10.22,-2.51,4,1,2,b if t else 'dark',skin={'north':r if t else 'malachite:toe'})
        c('F06 heel',.18,11.43,2.47,4.5,1.5,1,'dark',skin={'south':b+':register'})
        c('F07 leg brake',.15,8.22,2.39,4.5,4,1.5,'dark',skin={'south':'rib','east':a})
        if t==0:
            c('F08 shin',.27,8.28,-2.47,3.5,3.5,1,'dark',skin={'north':'carbon:shin'})
            c('F09 load strap',2.32,8.44,-.02,1,4,4.5,'graphite',skin={'east':'carbon:ankle'})
            c('F10 intake',.21,8.37,3.09,3,2.5,.5,'joint',skin={'south':'graphite:vent'})
        elif t==1:
            c('F08 shin',.14,8.24,-2.42,4.5,3,1,a,skin={'north':'ivory:stripe'})
            c('F09 calf rail',2.44,8.29,.14,1,3.5,5,b,skin={'east':'ivory:register'})
            c('F10 guide',.21,8.69,-3,1,.75,.25,l)
        else:
            c('F08 shin',.25,8.4,-2.48,4,3.5,1,a,skin={'north':'indigo:register'})
            c('F09 stride',2.57,8.49,-.24,1,4.5,5.5,'deep',skin={'north':'gold','east':'deep:bolt'})
            c('F10 drive',.38,8.52,-3.09,1,3,.25,'gold',skin={'north':l})
            c('F11 heel support',2.4,11,1.43,.75,1.5,3,'ivory')

def build(t):
    m=Mesh(('nano','quantum','quantum_apex')[t])
    for fn in (head,torso,arms,legs):fn(m,t)
    return m
