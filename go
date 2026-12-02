#!/bin/bash

export CLASSPATH=./bin:../PeerNet/bin:../PeerNet/lib/jep-2.3.0.jar:../PeerNet/lib/djep-1.0.0.jar

#java -Xmx2g -ea peernet.Simulator $*
echo "STARTING"
java -Xmx14g -ea peernet.Simulator $*
#java -agentpath:/usr/share/visualvm/profiler/lib/deployed/jdk16/linux-amd64/libprofilerinterface.so=/usr/share/visualvm/profiler/lib,5140 -ea peernet.Simulator $*
