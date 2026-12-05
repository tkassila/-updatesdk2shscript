# # /usr/bin/env sh
export DISPLAY=:0
[[ -s "/home/tk/.sdkman/bin/sdkman-init.sh" ]] && source "/home/tk/.sdkman/bin/sdkman-init.sh"
sdk use java 21.0.13.1-fx+5-librca
java -jar ./updatesdk2shscript.jar
