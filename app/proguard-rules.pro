# ReadPDF currently needs no custom keep rules. Keep this file so release
# builds have a stable place for rules when the PDF layer grows.

# Release optimization: R8 full mode plus aggressive access/repackage
# optimizations for a smaller, leaner runtime footprint.
-allowaccessmodification
-repackageclasses ''
-optimizationpasses 5
