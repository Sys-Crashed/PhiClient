using System;
using System.Globalization;
using System.IO;
using System.Threading;

namespace PhiLauncher.Core.Tests
{
    /// <summary>Console entry point for Launcher core checks and deterministic child-process tests.</summary>
    public static class Program
    {
        [STAThread]
        public static int Main(string[] args)
        {
            if (args.Length >= 2 && args[0] == "--child-exit")
            {
                int exitCode;
                int.TryParse(args[1], NumberStyles.Integer, CultureInfo.InvariantCulture, out exitCode);
                int sleepMs = 0;
                if (args.Length >= 4 && args[2] == "--child-sleep")
                    int.TryParse(args[3], NumberStyles.Integer, CultureInfo.InvariantCulture, out sleepMs);
                Console.WriteLine("child process running");
                if (sleepMs > 0) Thread.Sleep(sleepMs);
                Console.WriteLine("child process exiting with " + exitCode);
                return exitCode;
            }

            if (args.Length == 4 && args[0] == "--generate-fixtures")
            {
                string privateKey = File.ReadAllText(args[1]);
                FixtureGenerator.Generate(privateKey, args[2], args[3]);
                Console.WriteLine("Generated signed launcher fixtures.");
                return 0;
            }

            if (args.Length == 3 && args[0] == "--verify-launcher-feed")
            {
                string key = File.ReadAllText(args[2]);
                FeedCodec.ParseLauncher(File.ReadAllBytes(args[1]), key, true);
                Console.WriteLine("Verified signed launcher feed.");
                return 0;
            }

            if (args.Length == 3 && args[0] == "--verify-client-feed")
            {
                string key = File.ReadAllText(args[2]);
                FeedCodec.ParseClient(File.ReadAllBytes(args[1]), key, true);
                Console.WriteLine("Verified signed client feed.");
                return 0;
            }

            if (args.Length >= 4 && args[0] == "--smoke-install")
            {
                return PackSmoke.Run(args[1], args[2], args[3], args.Length >= 5 ? args[4] : string.Empty);
            }

            TestSuite suite = new TestSuite();
            FeedAndSettingsTests.Register(suite);
            InstallerTests.Register(suite);
            PlatformAndLayoutTests.Register(suite);
            return suite.Finish();
        }
    }
}
