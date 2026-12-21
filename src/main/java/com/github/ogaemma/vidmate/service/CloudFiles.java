package com.github.ogaemma.vidmate.service;

import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.ValueLayout;

/** Controls what macOS does with files and folders whose contents are only in iCloud or another cloud drive. */
final class CloudFiles {

    private static final Logger LOG = System.getLogger(CloudFiles.class.getName());

    // From <sys/resource.h>
    private static final int IOPOL_TYPE_VFS_MATERIALIZE_DATALESS_FILES = 3;
    private static final int IOPOL_SCOPE_THREAD = 1;
    private static final int IOPOL_MATERIALIZE_DATALESS_FILES_OFF = 1;

    private CloudFiles() {
    }

    /**
     * Makes reading such a folder fail right away on the current thread. By default macOS downloads it first,
     * which can take forever, and a search shouldn't fill the disk with downloads anyway.
     */
    static void skipOnThisThread() {
        try {
            var linker = Linker.nativeLinker();
            var function = linker.defaultLookup().find("setiopolicy_np");
            if (function.isEmpty()) return; // not macOS

            var setPolicy = linker.downcallHandle(function.get(), FunctionDescriptor.of(
                    ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));
            int result = (int) setPolicy.invokeExact(IOPOL_TYPE_VFS_MATERIALIZE_DATALESS_FILES,
                    IOPOL_SCOPE_THREAD, IOPOL_MATERIALIZE_DATALESS_FILES_OFF);
            if (result != 0) LOG.log(Level.WARNING, "macOS refused to skip cloud-only folders");
        } catch (Throwable e) { // invokeExact declares it; the search still works, only slower
            LOG.log(Level.WARNING, "Could not turn off downloading of cloud-only folders", e);
        }
    }
}
