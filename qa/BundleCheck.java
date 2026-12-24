import com.android.bundle.Config.BundleConfig;
import java.util.zip.ZipFile;

class BundleCheck {
    public static void main(String[] args) throws Exception {
        try (var zip = new ZipFile(args[0])) {
            var config = BundleConfig.parseFrom(zip.getInputStream(zip.getEntry("BundleConfig.pb")));
            var splits = config.getOptimizations().getSplitsConfig();
            System.out.println(splits);
            if (splits.getSplitDimensionList().stream().noneMatch(
                d -> d.getValue().name().equals("LANGUAGE") && d.getNegate())) {
                throw new AssertionError("Expected disabled language splitting");
            }
        }
    }
}
