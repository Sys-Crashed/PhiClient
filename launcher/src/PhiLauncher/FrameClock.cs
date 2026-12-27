using System;
using System.Collections.Generic;
using System.Windows.Media;

namespace PhiLauncher
{
    /// <summary>Single vsync-driven render clock that detaches completely while the UI is idle.</summary>
    public static class PhiFrameClock
    {
        private static readonly object Gate = new object();
        private static readonly List<EventHandler> Handlers = new List<EventHandler>();
        private static bool hooked;

        public static void Subscribe(EventHandler handler)
        {
            if (handler == null) return;
            lock (Gate)
            {
                if (Handlers.Contains(handler)) return;
                Handlers.Add(handler);
                if (!hooked)
                {
                    CompositionTarget.Rendering += OnRendering;
                    hooked = true;
                }
            }
        }

        public static void Unsubscribe(EventHandler handler)
        {
            if (handler == null) return;
            lock (Gate)
            {
                if (!Handlers.Remove(handler)) return;
                if (Handlers.Count == 0 && hooked)
                {
                    CompositionTarget.Rendering -= OnRendering;
                    hooked = false;
                }
            }
        }

        private static void OnRendering(object sender, EventArgs args)
        {
            EventHandler[] snapshot;
            lock (Gate)
            {
                snapshot = Handlers.ToArray();
            }
            for (int i = 0; i < snapshot.Length; i++)
            {
                snapshot[i](sender, args);
            }
        }
    }
}
