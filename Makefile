base_dir=$(abspath ./)

CHISEL_VERSION=3.6.0
MODEL ?= TestHarness
PROJECT ?= freechips.rocketchip.system
CFG_PROJECT ?= $(PROJECT)
CONFIG ?= $(CFG_PROJECT).DefaultConfig
MILL ?= mill
TOP ?= $(PROJECT).$(MODEL)

verilog:
	cd $(base_dir) && $(MILL) emulator[$(TOP),$(CONFIG)].mfccompiler.compile

clean:
	rm -rf out/
