package com.nextdesk.app.core.images

import org.junit.Assert.assertEquals
import org.junit.Test

class ImageStoreTest {
    @Test fun smallImageIsNotSubsampled() = assertEquals(1, ImageStore.sampleSize(1200, 800, 1600))
    @Test fun bigPhotoIsSubsampled() = assertEquals(2, ImageStore.sampleSize(4000, 3000, 1600))
    @Test fun hugeImageIsSubsampledMore() = assertEquals(4, ImageStore.sampleSize(8000, 6000, 1600))
}
