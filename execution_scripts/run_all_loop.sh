#!/bin/bash

###
# The script performs experiments for different hierarchical modes (see comment inline), KBucket refreshing periods and probining periods.
###

#configure Hierarchical mode -> 0=HKAD 8CL, 1=KAD 8CL, 2=HKAD 12CL
for HIER in 0 1 2; do
	HIERMODE=$HIER;
	#configure clustering
	FILE_POSTFIX="";
	CLUSTERS=8;
	if [ ${HIER} == "2" ]; then
		FILE_POSTFIX="2"
		CLUSTERS=12;
		HIERMODE=0;
	fi;
	sed -i "/locations_file/c\    locations_file     ./input_stats\/logs_locations${FILE_POSTFIX}.dat/" HKademlia.cfg
	sed -i "/country_latency_file/c\    country_latency_file	    ./input_stats\/logs_country_latency${FILE_POSTFIX}.dat/" HKademlia.cfg

	for KB_REFRESHPERIOD in 3600; do #0 will disable it
		sed -i "s/^  kbucketRefreshTimeLimit.*/  kbucketRefreshTimeLimit ${KB_REFRESHPERIOD}/" HKademlia.cfg
		
		#configure probing ->
		for PERIOD in 57600000; do
			sed -i "s/^HIERARCHICAL.*/HIERARCHICAL ${HIERMODE}/" HKademlia.cfg
			sed -i 's/^  periodicProbing .*/  periodicProbing true/' HKademlia.cfg
			sed -i "s/^  periodicProbingPeriod.*/  periodicProbingPeriod ${PERIOD}/" HKademlia.cfg
			
			OUTPUTFILE="/tmp/Hier${HIER}_prob${PERIOD}_cl${CLUSTERS}_KBrefresh${KB_REFRESHPERIOD}";
			
			cat HKademlia.cfg  > $OUTPUTFILE
			reset && javac $(find src/ -name "*.java") -cp ./src:../PeerNet/bin -d bin && ./go HKademlia.cfg  >> $OUTPUTFILE
			#sleep 60;
		done
	done
	
done
