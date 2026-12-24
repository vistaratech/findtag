// FindTag tag firmware. The tag broadcasts two Bluetooth messages at the same time:
//   1. FindTag: the tag's own id, for phones running the FindTag app (radar and alerts).
//   2. Google Find Hub: the registered key, which nearby Android phones pick up.
#include <stdio.h>
#include <string.h>
#include "esp_log.h"
#include "nvs_flash.h"
#include "nimble/nimble_port.h"
#include "nimble/nimble_port_freertos.h"
#include "host/ble_hs.h"
#include "tag_id.h"  // #define TAG_ID, and optionally GOOGLE_EID

#define LOG "findtag"
#define ADV_INTERVAL 160  // 100 ms, counted in 0.625 ms units

_Static_assert(sizeof(TAG_ID) - 1 == 12, "TAG_ID must be the 12 character public id");

static void broadcast(uint8_t instance, const char *what, const uint8_t *data, uint8_t length)
{
    struct ble_gap_ext_adv_params params = {
        .legacy_pdu = 1,  // old style packets, so that every phone hears them
        .own_addr_type = BLE_OWN_ADDR_PUBLIC,
        .primary_phy = BLE_HCI_LE_PHY_1M,
        .secondary_phy = BLE_HCI_LE_PHY_1M,
        .tx_power = 127,  // no preference
        .sid = instance,
        .itvl_min = ADV_INTERVAL,
        .itvl_max = ADV_INTERVAL,
    };
    int rc = ble_gap_ext_adv_configure(instance, &params, NULL, NULL, NULL);
    if (rc == 0) {
        struct os_mbuf *buffer = os_msys_get_pkthdr(length, 0);
        rc = buffer ? os_mbuf_append(buffer, data, length) : BLE_HS_ENOMEM;
        if (rc == 0) rc = ble_gap_ext_adv_set_data(instance, buffer);
    }
    if (rc == 0) rc = ble_gap_ext_adv_start(instance, 0, 0);
    ESP_LOGI(LOG, "%s broadcast: rc=%d active=%d", what, rc, ble_gap_ext_adv_active(instance));
}

static void advertise(void)
{
    // Flags, then manufacturer data: company 0xFFFF (testing only), "FT", version 1, tag id.
    static uint8_t findtag[22] = {0x02, 0x01, 0x06, 18, 0xFF, 0xFF, 0xFF, 'F', 'T', 1};
    memcpy(findtag + 10, TAG_ID, 12);
    broadcast(0, "FindTag", findtag, sizeof(findtag));

#ifdef GOOGLE_EID
    _Static_assert(sizeof(GOOGLE_EID) - 1 == 40, "GOOGLE_EID must be 40 hex characters");
    // Flags, then service data 0xFEAA: frame 0x41, 20 byte key, hashed flags 0.
    static uint8_t google[29] = {0x02, 0x01, 0x06, 0x19, 0x16, 0xAA, 0xFE, 0x41};
    for (int i = 0; i < 20; i++) {
        sscanf(GOOGLE_EID + 2 * i, "%2hhx", &google[8 + i]);
    }
    broadcast(1, "Google", google, sizeof(google));
#endif
}

static void host_task(void *arg)
{
    nimble_port_run();
    nimble_port_freertos_deinit();
}

void app_main(void)
{
    esp_err_t err = nvs_flash_init();
    if (err == ESP_ERR_NVS_NO_FREE_PAGES || err == ESP_ERR_NVS_NEW_VERSION_FOUND) {
        ESP_ERROR_CHECK(nvs_flash_erase());
        err = nvs_flash_init();
    }
    ESP_ERROR_CHECK(err);
    ESP_ERROR_CHECK(nimble_port_init());
    ble_hs_cfg.sync_cb = advertise;
    nimble_port_freertos_init(host_task);
}
