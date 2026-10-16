#!/bin/bash
A=~/Android/Sdk/platform-tools/adb; D=/workspace/naje-android/screens; mkdir -p $D
shot(){ name=$1; shift; $A shell am force-stop com.qelva.naje; $A shell am start -n com.qelva.naje/.MainActivity "$@" >/dev/null; sleep ${WAIT:-25}; $A exec-out screencap -p > $D/$name.png; echo $name; }
shot login --es screen login
shot chat-empty --ez preview true --es screen chat
shot chat-typed --ez preview true --es screen chat --es draft "حللي ملف المبيعات وطلّعلي تقرير"
shot chat-quote --ez preview true --es screen quote
shot chat-dark --ez preview true --es screen quote --ez dark true
shot studios --ez preview true --es screen studios
for s in agent imagine creative ad ident dev source cv prompt voice projects favorites store; do shot studio-$s --ez preview true --es screen studios --es studio $s; done
shot history --ez preview true --es screen history
shot files --ez preview true --es screen files
shot credits --ez preview true --es screen credits
shot settings --ez preview true --es screen settings
