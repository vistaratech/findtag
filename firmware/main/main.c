// FindTag tag firmware. The tag broadcasts two Bluetooth messages at the same time:
//   1. FindTag: the tag's own id, for phones running the FindTag app (radar and alerts).
//   2. Google Find Hub: the registered key, which nearby Android phones pick up.
// The app can also connect to the first one and ask the tag to ring, or to blink its light so
// that the phone's camera can pick out exactly where it is.
#include <stdbool.h>
#include <stdio.h>
#include <string.h>
#include "esp_log.h"
#include "nvs_flash.h"
#include "freertos/FreeRTOS.h"
#include "freertos/task.h"
#include "driver/gpio.h"
#include "driver/ledc.h"
#include "nimble/nimble_port.h"
#include "nimble/nimble_port_freertos.h"
#include "host/ble_hs.h"
#include "services/gap/ble_svc_gap.h"
#include "services/gatt/ble_svc_gatt.h"
#include "tag_id.h"  // #define TAG_ID, and optionally GOOGLE_EID

#define LOG "findtag"
#define ADV_INTERVAL 160  // 100 ms, counted in 0.625 ms units
#define BUZZER_PIN 4      // small piezo buzzer between this pin and GND
#define LED_PIN 8         // the blue light on the C3 Super Mini, lit when low
#define LAMP_PIN 3        // optional brighter blue or white LED, through 220 ohm to GND
#define BUZZER_HZ 2700    // small piezo buzzers are loudest around here
#define HALF_BLINK_MS 150 // the camera looks for exactly this rhythm (Blink.java in the app)

_Static_assert(sizeof(TAG_ID) - 1 == 12, "TAG_ID must be the 12 character public id");

static TaskHandle_t ringer;

// ---------------------------------------------------------------- ringing

// What the app can ask for; the rhythm is the same, so the light can be found while it beeps too.
enum { STOP = 0, RING = 1, LIGHT = 2 };

static void show(bool lit, bool loud)
{
    ledc_set_duty(LEDC_LOW_SPEED_MODE, LEDC_CHANNEL_0, lit && loud ? 512 : 0);  // half of 10 bits
    ledc_update_duty(LEDC_LOW_SPEED_MODE, LEDC_CHANNEL_0);
    gpio_set_level(LED_PIN, !lit);
    gpio_set_level(LAMP_PIN, lit);
}

static void ring_task(void *arg)
{
    uint32_t request = STOP;
    int left = 0;  // blinks still to do
    TickType_t next = 0;
    while (true) {
        // wait here while idle; while blinking only look whether something newer was asked
        if (xTaskNotifyWait(0, UINT32_MAX, &request, left ? 0 : portMAX_DELAY) == pdTRUE) {
            left = request == RING ? 20 : request == LIGHT ? 200 : 0;  // 6 seconds, 1 minute
            next = xTaskGetTickCount();
            ESP_LOGI(LOG, "asked for %d: %d blinks", (int)request, left);
        }
        if (left == 0) continue;
        left--;
        show(true, request == RING);
        vTaskDelayUntil(&next, pdMS_TO_TICKS(HALF_BLINK_MS));
        show(false, false);
        vTaskDelayUntil(&next, pdMS_TO_TICKS(HALF_BLINK_MS));
    }
}

static void ringer_start(void)
{
    ledc_timer_config_t timer = {
        .speed_mode = LEDC_LOW_SPEED_MODE,
        .duty_resolution = LEDC_TIMER_10_BIT,
        .timer_num = LEDC_TIMER_0,
        .freq_hz = BUZZER_HZ,
        .clk_cfg = LEDC_AUTO_CLK,
    };
    ledc_channel_config_t channel = {
        .gpio_num = BUZZER_PIN,
        .speed_mode = LEDC_LOW_SPEED_MODE,
        .channel = LEDC_CHANNEL_0,
        .timer_sel = LEDC_TIMER_0,
        .duty = 0,
    };
    ESP_ERROR_CHECK(ledc_timer_config(&timer));
    ESP_ERROR_CHECK(ledc_channel_config(&channel));
    gpio_reset_pin(LED_PIN);
    gpio_set_direction(LED_PIN, GPIO_MODE_OUTPUT);
    gpio_reset_pin(LAMP_PIN);
    gpio_set_direction(LAMP_PIN, GPIO_MODE_OUTPUT);
    show(false, false);
    xTaskCreate(ring_task, "ring", 3072, NULL, 5, &ringer);
}

// The "ring" service: write one byte, RING, LIGHT or STOP. The app knows these two ids.
// Anyone nearby could do the same, which is fine for a prototype but not for a product.
static const ble_uuid128_t ring_service =  // 6f1d0001-7a9e-4c3b-9f51-2d8c1e0a4b10
    BLE_UUID128_INIT(0x10, 0x4b, 0x0a, 0x1e, 0x8c, 0x2d, 0x51, 0x9f, 0x3b, 0x4c, 0x9e, 0x7a, 0x01, 0x00, 0x1d, 0x6f);
static const ble_uuid128_t ring_control =  // 6f1d0002-7a9e-4c3b-9f51-2d8c1e0a4b10
    BLE_UUID128_INIT(0x10, 0x4b, 0x0a, 0x1e, 0x8c, 0x2d, 0x51, 0x9f, 0x3b, 0x4c, 0x9e, 0x7a, 0x02, 0x00, 0x1d, 0x6f);

static int on_ring(uint16_t connection, uint16_t attribute, struct ble_gatt_access_ctxt *access, void *arg)
{
    if (access->op != BLE_GATT_ACCESS_OP_WRITE_CHR) return BLE_ATT_ERR_UNLIKELY;
    uint8_t request = 0;
    uint16_t length = 0;
    int rc = ble_hs_mbuf_to_flat(access->om, &request, sizeof(request), &length);
    if (rc != 0 || length != 1 || request > LIGHT) return BLE_ATT_ERR_INVALID_ATTR_VALUE_LEN;
    xTaskNotify(ringer, request, eSetValueWithOverwrite);
    return 0;
}

static const struct ble_gatt_svc_def services[] = {
    {
        .type = BLE_GATT_SVC_TYPE_PRIMARY,
        .uuid = &ring_service.u,
        .characteristics = (struct ble_gatt_chr_def[]){
            {.uuid = &ring_control.u, .access_cb = on_ring, .flags = BLE_GATT_CHR_F_WRITE},
            {0},
        },
    },
    {0},
};

// ---------------------------------------------------------------- broadcasting

// A connection stops the broadcast it came in on, so it is started again straight away
// (the tag must still be heard while someone is connected) and again when they leave.
static int on_connection(struct ble_gap_event *event, void *arg)
{
    if (event->type == BLE_GAP_EVENT_CONNECT || event->type == BLE_GAP_EVENT_DISCONNECT) {
        int rc = ble_gap_ext_adv_start(0, 0, 0);
        if (rc != 0 && rc != BLE_HS_EALREADY) ESP_LOGW(LOG, "restart: rc=%d", rc);
    }
    return 0;
}

static void broadcast(uint8_t instance, const char *what, bool connectable, const uint8_t *data, uint8_t length)
{
    struct ble_gap_ext_adv_params params = {
        .connectable = connectable,
        .scannable = connectable,  // old style connectable packets must be both
        .legacy_pdu = 1,  // old style packets, so that every phone hears them
        .own_addr_type = BLE_OWN_ADDR_PUBLIC,
        .primary_phy = BLE_HCI_LE_PHY_1M,
        .secondary_phy = BLE_HCI_LE_PHY_1M,
        .tx_power = 127,  // no preference
        .sid = instance,
        .itvl_min = ADV_INTERVAL,
        .itvl_max = ADV_INTERVAL,
    };
    int rc = ble_gap_ext_adv_configure(instance, &params, NULL, connectable ? on_connection : NULL, NULL);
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
    broadcast(0, "FindTag", true, findtag, sizeof(findtag));

#ifdef GOOGLE_EID
    _Static_assert(sizeof(GOOGLE_EID) - 1 == 40, "GOOGLE_EID must be 40 hex characters");
    // Flags, then service data 0xFEAA: frame 0x41, 20 byte key, hashed flags 0.
    static uint8_t google[29] = {0x02, 0x01, 0x06, 0x19, 0x16, 0xAA, 0xFE, 0x41};
    for (int i = 0; i < 20; i++) {
        sscanf(GOOGLE_EID + 2 * i, "%2hhx", &google[8 + i]);
    }
    broadcast(1, "Google", false, google, sizeof(google));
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
    ringer_start();
    ESP_ERROR_CHECK(nimble_port_init());
    ble_svc_gap_init();
    ble_svc_gatt_init();
    ESP_ERROR_CHECK(ble_gatts_count_cfg(services));
    ESP_ERROR_CHECK(ble_gatts_add_svcs(services));
    ble_hs_cfg.sync_cb = advertise;
    nimble_port_freertos_init(host_task);
}
