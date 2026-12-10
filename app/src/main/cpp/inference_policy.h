#pragma once
#include <cmath>
#include <cstdint>
#include <limits>
#include <vector>
#include <algorithm>

namespace dikora {
inline constexpr int max_context_tokens = 4096;
inline constexpr int max_threads = 8;
inline bool valid_batch(int count, int array_length, int consumed, int capacity) {
    return count > 0 && count <= array_length && consumed >= 0 && capacity > 0 &&
        consumed <= capacity && count <= capacity - consumed;
}
inline bool valid_token(int token, int vocab) { return token >= 0 && token < vocab; }
inline int best_token(const float* logits, int vocab, const std::vector<int32_t>& recent, float penalty) {
    if (!logits || vocab <= 0 || !std::isfinite(penalty) || penalty < 1.0f) return -1;
    int best = -1;
    float best_value = -std::numeric_limits<float>::infinity();
    // Repeat penalty applies once per distinct recent token; never mutate runtime-owned logits.
    std::vector<int32_t> unique = recent;
    std::sort(unique.begin(), unique.end());
    unique.erase(std::unique(unique.begin(), unique.end()), unique.end());
    auto next = unique.begin();
    for (int id = 0; id < vocab; ++id) {
        while (next != unique.end() && *next < id) ++next;
        float value = logits[id];
        if (!std::isfinite(value)) continue;
        if (next != unique.end() && *next == id) value = value > 0.0f ? value / penalty : value * penalty;
        if (std::isfinite(value) && value > best_value) { best = id; best_value = value; }
    }
    return best;
}
}
