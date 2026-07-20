Set-Location 'D:\PhpstormProjects\www\Mobiling'

$env:MOBILING_ANDROID_DEVICE_SERIAL = '14a7d7fc'

& 'C:\Program Files\nodejs\node.exe' 'D:\PhpstormProjects\www\Mobiling\watchdog\standalone.mjs' 
    1>> 'D:\PhpstormProjects\www\Mobiling\watchdog\runtime\process\stdout.log' 
    2>> 'D:\PhpstormProjects\www\Mobiling\watchdog\runtime\process\stderr.log'
