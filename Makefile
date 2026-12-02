ifneq ($(MODE),)
ifneq ($(words $(MODE)),1)
$(error Invalid MODE '$(MODE)'. Use MODE=debug or MODE=release)
endif
ifeq ($(filter debug release,$(MODE)),)
$(error Invalid MODE '$(MODE)'. Use MODE=debug or MODE=release)
endif
endif

JNI_MODE := $(if $(filter debug,$(MODE)),debug,release)
ANDROID_MODE := $(if $(filter release,$(MODE)),release,debug)
ANDROID_GRADLE_TASK := $(if $(filter release,$(ANDROID_MODE)),:app:assembleRelease,:app:assembleDebug)
INSTALL_FLAGS := $(strip $(if $(SERIAL),-s $(SERIAL),) $(if $(SKIP_RUST),--skip-rust,))

.PHONY: test check build-jni build-jni-debug build-jni-release build-android build-debug build-release build install install-debug install-release clean

test:
	cargo test --workspace

check:
	cargo check --workspace

build-jni:
	./tools/scripts/build_rust_android.sh --$(JNI_MODE)

build-jni-debug:
	./tools/scripts/build_rust_android.sh --debug

build-jni-release:
	./tools/scripts/build_rust_android.sh --release

build-android:
	cd apps/android && ./gradlew $(ANDROID_GRADLE_TASK)

build-debug:
	cd apps/android && ./gradlew :app:assembleDebug

build-release:
	cd apps/android && ./gradlew :app:assembleRelease

build: build-jni
	$(MAKE) build-android MODE=$(ANDROID_MODE)

install:
	./tools/scripts/build_and_install.sh --$(ANDROID_MODE)$(if $(INSTALL_FLAGS), $(INSTALL_FLAGS),)

install-debug:
	./tools/scripts/build_and_install.sh --debug$(if $(INSTALL_FLAGS), $(INSTALL_FLAGS),)

install-release:
	./tools/scripts/build_and_install.sh --release$(if $(INSTALL_FLAGS), $(INSTALL_FLAGS),)

clean:
	cargo clean
	cd apps/android && ./gradlew clean
