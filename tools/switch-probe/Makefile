ifeq ($(strip $(DEVKITPRO)),)
$(error Set DEVKITPRO to a Switch devkitPro installation)
endif

include $(DEVKITPRO)/libnx/switch_rules

output := ../../build/hk-map-probe
arch := -march=armv8-a+crc+crypto -mtp=soft -fPIE

.PHONY: all
all: $(output).nro

$(output).elf: probe.c
	@mkdir -p $(dir $@)
	$(CC) $(arch) -Wall -Wextra -Werror -O2 -I$(LIBNX)/include \
		-specs=$(LIBNX)/switch.specs $< -L$(LIBNX)/lib -lnx -o $@

$(output).nacp: Makefile
	@mkdir -p $(dir $@)
	nacptool --create "HK Map Probe" "HK Map" 1.0.0 $@

$(output).nro: $(output).elf $(output).nacp
	elf2nro $< $@ --nacp=$(output).nacp
