<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration {
    public function up(): void
    {
        Schema::create('avidtel_wifi_pilot_requests', function (Blueprint $table): void {
            $table->string('request_id', 36)->primary();
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('avidtel_wifi_pilot_requests');
    }
};
