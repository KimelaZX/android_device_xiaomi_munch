/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

#include <dlfcn.h>
#include <errno.h>
#include <stdint.h>
#include <tinyalsa/asoundlib.h>

/*
 * The SoundTrigger HAL passes arrays of int to mixer_ctl_set_array(), but
 * tinyalsa reads integer controls as arrays of long. The two only have the
 * same size on 32-bit, so widen the values first.
 */
extern "C" int mixer_ctl_set_array(struct mixer_ctl* ctl, const void* array, size_t count) {
    using set_array_fn = int (*)(struct mixer_ctl*, const void*, size_t);
    static const auto real_fn =
            reinterpret_cast<set_array_fn>(dlsym(RTLD_NEXT, "mixer_ctl_set_array"));
    constexpr size_t kMaxValues = 128;  // snd_ctl_elem_value.value.integer

    if (!real_fn) {
        return -ENOSYS;
    }

    if (ctl && array && count > 0 && count <= kMaxValues) {
        const enum mixer_ctl_type type = mixer_ctl_get_type(ctl);
        if (type == MIXER_CTL_TYPE_INT || type == MIXER_CTL_TYPE_BOOL) {
            const int32_t* src = static_cast<const int32_t*>(array);
            long values[kMaxValues];
            for (size_t i = 0; i < count; ++i) {
                values[i] = src[i];
            }
            return real_fn(ctl, values, count);
        }
    }

    return real_fn(ctl, array, count);
}
