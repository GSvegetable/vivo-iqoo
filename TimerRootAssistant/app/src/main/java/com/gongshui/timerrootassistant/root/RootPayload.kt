package com.gongshui.timerrootassistant.root

/**
 * Everything GsRoot knows about the exploit payload it ships.
 *
 * The payload is the v19.1 build of the iPA2453 timer exploit.  v19.1 is the
 * revision that was verified on a real iQOO Pad 2: the chain reaches uid 0 and
 * leaves an interactive root shell behind.  The later v20-v26 line targets the
 * full capability endgame and has no reproducible device record yet, so it is
 * deliberately not shipped.
 */
object RootPayload {

    /** Directory the payload is deployed to. It is world readable by design. */
    const val REMOTE_DIR = "/data/local/tmp"

    const val BINARY_NAME = "timer_vivo19"
    const val CONF_NAME = "timer.conf"
    const val BOOTSTRAP_NAME = "gsroot_bootstrap.sh"

    const val BINARY_ASSET = "payload/timer_vivo19"
    const val CONF_ASSET = "payload/timer.conf"
    const val BOOTSTRAP_ASSET = "payload/gsroot_bootstrap.sh"

    /** md5 of the shipped v19.1 binary, verified again on the device. */
    const val BINARY_MD5 = "14cad18d7895ffc2cbf35c9b262288b9"

    /** Handshake version the binary expects from the app. */
    const val APP_PROTOCOL = 3

    /** The only kernel line the shipped profile was derived from. */
    const val TARGET_KERNEL = "6.1.172-android14-11-maybe-dirty"

    /** Device identifiers that belong to the targeted tablet. */
    val TARGET_MODELS = listOf("iPA2453", "DPD2345", "iQOO Pad2")

    /** Log file the exploit writes on the device. */
    const val REMOTE_LOG = "$REMOTE_DIR/timer_last.log"

    /** Proof file written by the root shell. */
    const val REMOTE_PROOF = "$REMOTE_DIR/root_proof.txt"

    /** Step file written by the exploit child. */
    const val REMOTE_STEP = "$REMOTE_DIR/child_step.txt"

    /** Persistent root command channel created by the bootstrap script. */
    const val CHANNEL_DIR = "$REMOTE_DIR/rootsh"
    const val CHANNEL_IN = "$CHANNEL_DIR/in"
    const val CHANNEL_OUT = "$CHANNEL_DIR/out"

    const val BINARY_MODE = "755"
    const val TEXT_MODE = "644"
}
