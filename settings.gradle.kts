rootProject.name = "NMS188"

// Integration harness: runs the plugin's NMS paths on a real Paper 1.8.8 server.
// Kept as a separate build so its server-only dependencies never leak into the plugin.
include("verify")
