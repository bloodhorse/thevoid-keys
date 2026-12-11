#!/bin/sh
# the neon board from the mac, live on his phone (NeonReceiver.kt). prints the neon as it stands after.
#   sh tools/neon.sh                      what it is now
#   sh tools/neon.sh reach=70 glow=.6     change knobs (radius reach solid line hot glow spread blur fill flick sym after flare bloom wash,
#                                         frame ink mod as rrggbb, on=0/1)
#   sh tools/neon.sh houseviolet          a palette: mimix house whiteink houseviolet
#   sh tools/neon.sh reset                back to DEFAULT_NEON (AppDb.kt)
# the words go to the phone as one quoted string: unquoted, its shell splits them and only the first lands.
S=$(sh ~/tower/forge/thevoid/tools/serial.sh) || exit 1
PKG=${NEON_PKG:-com.bekh.thevoid.keys.debug}
case "$*" in
  '') extra='' ;;
  reset) extra='--ez reset true' ;;
  *) extra="--es set '$*'" ;;
esac
adb -s "$S" shell "am broadcast -a com.bekh.thevoid.keys.NEON -p $PKG $extra" |
  sed -n 's/^Broadcast completed: result=0, data="\(.*\)"$/\1/p' | tr ' ' '\n' | paste -sd' ' -
