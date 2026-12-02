#!/bin/bash

# log filename  -> $1
# send log to file LOG (optionally enable only INFO logging for time and space economy)

SEPERATOR="====================="
MAXHOPS=8

echo $SEPERATOR
echo "Estimate {avg-hops | number-of-events}"
echo $SEPERATOR

printf "True joining peers " 
cat $1 | grep "Joining" | wc -l

printf "True failing peers " 
cat $1 | grep "leaving" | wc -l

printf "True available sources " 
cat $1 | grep "::Lookup " > /tmp/TrueAvailSources
cat /tmp/TrueAvailSources | awk 'BEGIN{sum=0}{sum+=$9}END{print "{ " sum/NR" | "NR" }"}'

printf "store latency " 
cat $1 | grep StoreResult > /tmp/StoreResultTmp
cat /tmp/StoreResultTmp | awk 'BEGIN{sum=0}{sum+=$12}END{print "{ " sum/NR" | "NR" }"}'

printf "store "
cat /tmp/StoreResultTmp | awk 'BEGIN{sum=0}{sum+=$10}END{print "{ " sum/NR" | "NR" }"}'

printf "store Destinations"
cat /tmp/StoreResultTmp | awk 'BEGIN{sum=0}{sum+=$7}END{print "{ " sum/NR" | "NR" }"}'

printf "Inter-to-Intra store ratio "
cat /tmp/StoreResultTmp | awk 'BEGIN{sum=0; sum2=0}{sum+=$14; sum2+=$16}END{print "{ " sum/sum2 " }"}'
rm /tmp/StoreResultTmp;

#printf "store (retransmitted)"
#cat $1 | grep storeLocally | grep retransmission | awk 'BEGIN{sum=0}{sum+=$6}END{print "{ " sum/NR" | "NR"}"}'

printf "lookup latency (all) " 
cat $1 | grep LookupResult  > /tmp/LookupResultTmp
cat /tmp/LookupResultTmp | awk 'BEGIN{sum=0}{sum+=$8}END{print "{ " sum/NR" | "NR" }"}'

printf "lookup (all) " 
cat /tmp/LookupResultTmp | awk 'BEGIN{sum=0}{sum+=$6}END{print "{ " sum/NR" | "NR" }"}'

printf "lookup (successfull) " 
cat /tmp/LookupResultTmp | grep " FOUND" | awk 'BEGIN{sum=0}{sum+=$6}END{print "{ " sum/NR" | "NR" }"}'

printf "lookup (failed) " 
cat /tmp/LookupResultTmp | grep "NOT_FOUND" | awk 'BEGIN{sum=0}{sum+=$6}END{print "{ " sum/NR" | "NR" }"}'

#printf "KBuckets size " 
#cat $1 | grep kbuckets_size | awk 'BEGIN{sum=0}{sum+=$7}END{print "{ " sum/NR" | "NR" }"}'

#printf "Suggested peers " 
#cat $1 | grep suggestion_counter | awk 'BEGIN{sum=0}{sum+=$3}END{print "{ " sum/NR" | "NR" }"}'

printf "Inter-to-Intra lookup ratio "
cat /tmp/LookupResultTmp | awk 'BEGIN{sum=0; sum2=0}{sum+=$11; sum2+=$13}END{print "{ " sum/sum2 " }"}'

printf "lookup (replica) " 
cat /tmp/LookupResultTmp | grep CACHED | awk 'BEGIN{sum=0}{sum+=$6}END{print "{ " sum/NR" | "NR" }"}'
echo ; # in case caching is disabled, force changing line

rm /tmp/LookupResultTmp;

####
## maintenance costs
####
printf "PROBE_Requests " 
cat $1 | grep PROBE_REQUEST > /tmp/PROBEResultTmp 
cat /tmp/PROBEResultTmp | grep PROBE_REQUEST: | tail -n 1 | awk '{print $3}' > /tmp/PROBEResultTmp_0
if [ `cat /tmp/PROBEResultTmp_0 | wc -l` == "0" ]; then echo "0"; else cat /tmp/PROBEResultTmp_0 ; fi;
printf "PROBE_FAIURE_Detections "
cat /tmp/PROBEResultTmp | grep "PROBE_REQUEST that" | tail -n 1 | awk '{print $5}'  > /tmp/PROBEResultTmp_0
if [ `cat /tmp/PROBEResultTmp_0 | wc -l` == "0" ]; then echo "0"; else cat /tmp/PROBEResultTmp_0 ; fi;
printf "KBucket_Refreshes " 
cat $1 | grep RefreshKbuckets | wc -l

rm /tmp/PROBEResultTmp
rm  /tmp/PROBEResultTmp_0;


#printf "lookup (retransmitted) " 
#cat $1 | grep resolveLookupLocally | grep retransmission | awk 'BEGIN{sum=0}{sum+=$7}END{print "{ " sum/NR" | "NR" }"}'

#printf "Re-transmitted/-routed messages (error-recovery) " 
#cat $1 | grep Rerouting | wc -l

#printf "Average RT - LS capacity " 
#cat $1 | grep logMaintenanceStats | awk 'BEGIN{avg=0; avg2=0}{avg += $2; avg2 += $4}END{print avg / NR" " avg2 / NR}'

#if [ false ]; then # TODO: make it optional through command line parameter
	#echo $SEPERATOR
	#echo "Distribution of hops"
	#echo $SEPERATOR
	#echo "store"
	#for i in {0..8}; do cat $1 | grep StoreResult | awk -v hops=$i 'BEGIN{cnt=0}{if($10==hops) cnt++; }END{print "hop"hops": "cnt}'; done
	#echo "lookup (successfull) "
	#for (( i=0; i <= ${MAXHOPS}; i++ )); do cat $1 | grep LookupResult | grep " FOUND" | awk -v hops=$i 'BEGIN{cnt=0}{if($6==hops) cnt++; }END{print "hop"hops": "cnt}'; done
#fi;
# maintenance
# for i in /tmp/res_*; do cat $i | grep logMainten | awk 'BEGIN{s1=0;s2=0;s3=0;s4=0;}{s1+=$2; s2+=$4; s3=$6; s4+=$8}END{print s1/NR" "s2/NR" "s3/NR" "s4/NR}'; done


