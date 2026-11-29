#include <arpa/inet.h>
#include <netinet/in.h>
#include <stdio.h>
#include <switch.h>
#include <sys/socket.h>
#include <unistd.h>

static void try_local_connection(void) {
    const struct sockaddr_in address = {
        .sin_family = AF_INET,
        .sin_port = htons(42681),
        .sin_addr.s_addr = htonl(INADDR_LOOPBACK),
    };
    const char message[] = "HKMAP-PROBE\n";
    int fd = socket(AF_INET, SOCK_STREAM, 0);
    if (fd < 0) {
        perror("socket");
        return;
    }
    if (connect(fd, (const struct sockaddr *)&address, sizeof address) < 0) {
        perror("connect");
    } else if (send(fd, message, sizeof message - 1, 0) != (ssize_t)(sizeof message - 1)) {
        puts("Could not send the complete probe message.");
    } else {
        puts("Sent HKMAP-PROBE to 127.0.0.1:42681.");
    }
    close(fd);
}

int main(void) {
    consoleInit(NULL);
    padConfigureInput(1, HidNpadStyleSet_NpadStandard);
    PadState pad;
    padInitializeDefault(&pad);
    Result result = socketInitializeDefault();
    if (R_SUCCEEDED(result)) {
        try_local_connection();
        puts("Press A to retry the local connection.");
    } else {
        printf("Socket service could not start (0x%08X).\n", result);
    }
    puts("Press Plus to exit.");

    while (appletMainLoop()) {
        padUpdate(&pad);
        u64 buttons = padGetButtonsDown(&pad);
        if (buttons & HidNpadButton_Plus) {
            break;
        }
        if (R_SUCCEEDED(result) && (buttons & HidNpadButton_A)) {
            try_local_connection();
        }
        consoleUpdate(NULL);
    }
    if (R_SUCCEEDED(result)) {
        socketExit();
    }
    consoleExit(NULL);
    return 0;
}
