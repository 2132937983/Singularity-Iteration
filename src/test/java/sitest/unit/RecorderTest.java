package sitest.unit;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import com.miophas.singularity_iteration.common.energy.Recorder;
import org.junit.jupiter.api.Test;

/** Two byte records of a machine travel to its screen in one row of ints. */
class RecorderTest {
    @Test
    void packedRecordsComeBackInOrder() {
        byte[] a = {1, (byte) 200, 3, (byte) 255}, b = {9, 0, (byte) 128, 7};
        int[] packed = Recorder.pack(a, b);
        assertArrayEquals(new int[] {1, 200, 3, 255}, Recorder.unpack(i -> packed[i], 4, 0));
        assertArrayEquals(new int[] {9, 0, 128, 7}, Recorder.unpack(i -> packed[i], 4, 1));
    }
}
