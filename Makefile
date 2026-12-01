.PHONY: test check build-jni build-android build-release build install clean

test:
	cargo test --workspace

check:
	cargo check --workspace

build-jni:
	./tools/scripts/build_rust_android.sh

build-android:
	cd apps/android && ./gradlew :app:assembleDebug

build-release:
	cd apps/android && ./gradlew :app:assembleRelease

build: build-jni
	$(MAKE) build-android

install:
	./tools/scripts/build_and_install.sh $(if $(SERIAL),-s $(SERIAL),)

clean:
	cargo clean
	cd apps/android && ./gradlew clean
