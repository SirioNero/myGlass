import sys, hashlib
from loguru import logger
logger.remove()
from androguard.core.apk import APK
a = APK(sys.argv[1])
print("package:", a.get_package(), "| versionCode", a.get_androidversion_code(), "| versionName", a.get_androidversion_name(), "| target", a.get_target_sdk_version(), "| min", a.get_min_sdk_version())
print("signed: v1", a.is_signed_v1(), "v2", a.is_signed_v2(), "v3", a.is_signed_v3())
certs = {hashlib.sha256(c).hexdigest() for c in (a.get_certificates_der_v2() or []) + (a.get_certificates_der_v3() or [])}
print("certificate:", certs, "| the one of before:", certs == {"e477a4794b984927360e9ae4a31e87cb08a26c54e0e27e4334116d1c7cdccc31"})
print("permissions:", sorted(a.get_permissions()))
print("INTERNET:", "android.permission.INTERNET" in a.get_permissions(), "| debuggable:", a.get_attribute_value("application", "debuggable"))
