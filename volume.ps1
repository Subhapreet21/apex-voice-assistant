param($mode, $value)

$code = @"
using System;
using System.Runtime.InteropServices;

namespace AudioTool {
    [Guid("5CDF2C82-841E-4546-9722-0CF74078229A"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    public interface IAudioEndpointVolume {
        int RegisterControlChangeNotify(IntPtr pNotify);
        int UnregisterControlChangeNotify(IntPtr pNotify);
        int GetChannelCount(out int pnChannelCount);
        int SetMasterVolumeLevel(float fLevelDB, Guid pguidEventContext);
        int SetMasterVolumeLevelScalar(float fLevel, Guid pguidEventContext);
        int GetMasterVolumeLevel(out float pfLevelDB);
        int GetMasterVolumeLevelScalar(out float pfLevel);
    }

    [Guid("D666063F-1587-4E43-81F1-B948E807363F"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    public interface IMMDevice {
        int Activate(ref Guid id, int clsCtx, int activationParams, out object interfacePointer);
    }

    [Guid("A95664D2-9614-4F35-A746-DE8DB63617E6"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    public interface IMMDeviceEnumerator {
        int EnumAudioEndpoints(int dataFlow, int dwStateMask, out object ppDevices);
        int GetDefaultAudioEndpoint(int dataFlow, int role, out IMMDevice ppEndpoint);
    }

    [ComImport, Guid("BCDE0395-E52F-467C-8E3D-C4579291692E")]
    public class MMDeviceEnumeratorComObject { }

    public class Volume {
        public static float Get() {
            try {
                MMDeviceEnumeratorComObject enumerator = new MMDeviceEnumeratorComObject();
                IMMDeviceEnumerator devEnum = (IMMDeviceEnumerator)enumerator;
                IMMDevice defaultDev;
                devEnum.GetDefaultAudioEndpoint(0, 1, out defaultDev);
                
                Guid iid = typeof(IAudioEndpointVolume).GUID;
                object o;
                defaultDev.Activate(ref iid, 23, 0, out o);
                IAudioEndpointVolume vol = (IAudioEndpointVolume)o;
                
                float level;
                vol.GetMasterVolumeLevelScalar(out level);
                return level * 100;
            } catch { return -1; }
        }

        public static void Set(float val) {
            try {
                MMDeviceEnumeratorComObject enumerator = new MMDeviceEnumeratorComObject();
                IMMDeviceEnumerator devEnum = (IMMDeviceEnumerator)enumerator;
                IMMDevice defaultDev;
                devEnum.GetDefaultAudioEndpoint(0, 1, out defaultDev);
                
                Guid iid = typeof(IAudioEndpointVolume).GUID;
                object o;
                defaultDev.Activate(ref iid, 23, 0, out o);
                IAudioEndpointVolume vol = (IAudioEndpointVolume)o;
                
                vol.SetMasterVolumeLevelScalar(val / 100.0f, Guid.Empty);
            } catch {}
        }
    }
}
"@

Add-Type -TypeDefinition $code -Language CSharp

if ($mode -eq "get") {
    [AudioTool.Volume]::Get()
} elseif ($mode -eq "set") {
    [AudioTool.Volume]::Set($value)
}
