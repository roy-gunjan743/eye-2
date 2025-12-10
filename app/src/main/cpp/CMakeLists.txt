cmake_minimum_required(VERSION 3.10.2)
project(native_lib)

# Use modern C++ standard
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# Source files
set(SOURCE_FILES
        native_api.cpp
)

# If another CMake invocation already created a target named "native-lib",
# avoid creating it again (prevents add_library duplicate-target error).
if (NOT TARGET native-lib)
    message(STATUS "Creating native-lib target from CMakeLists.txt")
    add_library(
            native-lib
            SHARED
            ${SOURCE_FILES}
    )

    # Allow includes from this directory (so odir_dataset_filenames.h is found)
    target_include_directories(native-lib
            PRIVATE
            ${CMAKE_CURRENT_SOURCE_DIR}
    )

    # Link with Android log library
    find_library(log-lib log)
    if (log-lib)
        target_link_libraries(native-lib PRIVATE ${log-lib})
    else()
        message(WARNING "log library not found (find_library returned empty).")
    endif()

    # recommended flags (optional)
    # target_compile_options(native-lib PRIVATE -Wall -Wextra)
else()
    message(STATUS "native-lib target already exists; skipping add_library")
endif()
