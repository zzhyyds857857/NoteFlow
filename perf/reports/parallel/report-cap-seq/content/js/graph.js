/*
   Licensed to the Apache Software Foundation (ASF) under one or more
   contributor license agreements.  See the NOTICE file distributed with
   this work for additional information regarding copyright ownership.
   The ASF licenses this file to You under the Apache License, Version 2.0
   (the "License"); you may not use this file except in compliance with
   the License.  You may obtain a copy of the License at

       http://www.apache.org/licenses/LICENSE-2.0

   Unless required by applicable law or agreed to in writing, software
   distributed under the License is distributed on an "AS IS" BASIS,
   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
   See the License for the specific language governing permissions and
   limitations under the License.
*/
$(document).ready(function() {

    $(".click-title").mouseenter( function(    e){
        e.preventDefault();
        this.style.cursor="pointer";
    });
    $(".click-title").mousedown( function(event){
        event.preventDefault();
    });

    // Ugly code while this script is shared among several pages
    try{
        refreshHitsPerSecond(true);
    } catch(e){}
    try{
        refreshResponseTimeOverTime(true);
    } catch(e){}
    try{
        refreshResponseTimePercentiles();
    } catch(e){}
});


var responseTimePercentilesInfos = {
        data: {"result": {"minY": 3.0, "minX": 0.0, "maxY": 11219.0, "series": [{"data": [[0.0, 3.0], [0.1, 6.0], [0.2, 6.0], [0.3, 6.0], [0.4, 6.0], [0.5, 6.0], [0.6, 6.0], [0.7, 6.0], [0.8, 6.0], [0.9, 6.0], [1.0, 6.0], [1.1, 6.0], [1.2, 6.0], [1.3, 6.0], [1.4, 6.0], [1.5, 6.0], [1.6, 6.0], [1.7, 6.0], [1.8, 6.0], [1.9, 6.0], [2.0, 6.0], [2.1, 7.0], [2.2, 7.0], [2.3, 7.0], [2.4, 7.0], [2.5, 7.0], [2.6, 7.0], [2.7, 7.0], [2.8, 7.0], [2.9, 7.0], [3.0, 7.0], [3.1, 7.0], [3.2, 7.0], [3.3, 7.0], [3.4, 7.0], [3.5, 7.0], [3.6, 7.0], [3.7, 7.0], [3.8, 7.0], [3.9, 7.0], [4.0, 7.0], [4.1, 7.0], [4.2, 7.0], [4.3, 7.0], [4.4, 7.0], [4.5, 7.0], [4.6, 7.0], [4.7, 7.0], [4.8, 7.0], [4.9, 7.0], [5.0, 7.0], [5.1, 7.0], [5.2, 7.0], [5.3, 7.0], [5.4, 7.0], [5.5, 7.0], [5.6, 7.0], [5.7, 7.0], [5.8, 7.0], [5.9, 7.0], [6.0, 7.0], [6.1, 7.0], [6.2, 7.0], [6.3, 7.0], [6.4, 7.0], [6.5, 7.0], [6.6, 7.0], [6.7, 7.0], [6.8, 7.0], [6.9, 7.0], [7.0, 7.0], [7.1, 7.0], [7.2, 7.0], [7.3, 7.0], [7.4, 7.0], [7.5, 7.0], [7.6, 7.0], [7.7, 7.0], [7.8, 7.0], [7.9, 7.0], [8.0, 7.0], [8.1, 7.0], [8.2, 7.0], [8.3, 7.0], [8.4, 7.0], [8.5, 7.0], [8.6, 7.0], [8.7, 7.0], [8.8, 7.0], [8.9, 7.0], [9.0, 7.0], [9.1, 7.0], [9.2, 7.0], [9.3, 7.0], [9.4, 7.0], [9.5, 7.0], [9.6, 7.0], [9.7, 7.0], [9.8, 7.0], [9.9, 7.0], [10.0, 7.0], [10.1, 7.0], [10.2, 7.0], [10.3, 7.0], [10.4, 7.0], [10.5, 7.0], [10.6, 7.0], [10.7, 7.0], [10.8, 7.0], [10.9, 7.0], [11.0, 7.0], [11.1, 7.0], [11.2, 7.0], [11.3, 7.0], [11.4, 7.0], [11.5, 7.0], [11.6, 7.0], [11.7, 7.0], [11.8, 7.0], [11.9, 7.0], [12.0, 7.0], [12.1, 7.0], [12.2, 7.0], [12.3, 7.0], [12.4, 7.0], [12.5, 7.0], [12.6, 7.0], [12.7, 7.0], [12.8, 7.0], [12.9, 7.0], [13.0, 7.0], [13.1, 7.0], [13.2, 7.0], [13.3, 7.0], [13.4, 7.0], [13.5, 7.0], [13.6, 7.0], [13.7, 7.0], [13.8, 7.0], [13.9, 7.0], [14.0, 7.0], [14.1, 7.0], [14.2, 7.0], [14.3, 7.0], [14.4, 7.0], [14.5, 7.0], [14.6, 7.0], [14.7, 7.0], [14.8, 7.0], [14.9, 7.0], [15.0, 7.0], [15.1, 7.0], [15.2, 7.0], [15.3, 7.0], [15.4, 7.0], [15.5, 7.0], [15.6, 7.0], [15.7, 7.0], [15.8, 7.0], [15.9, 7.0], [16.0, 7.0], [16.1, 7.0], [16.2, 7.0], [16.3, 7.0], [16.4, 7.0], [16.5, 7.0], [16.6, 7.0], [16.7, 7.0], [16.8, 7.0], [16.9, 7.0], [17.0, 7.0], [17.1, 7.0], [17.2, 7.0], [17.3, 7.0], [17.4, 7.0], [17.5, 7.0], [17.6, 7.0], [17.7, 7.0], [17.8, 7.0], [17.9, 7.0], [18.0, 7.0], [18.1, 7.0], [18.2, 7.0], [18.3, 7.0], [18.4, 7.0], [18.5, 7.0], [18.6, 7.0], [18.7, 7.0], [18.8, 7.0], [18.9, 7.0], [19.0, 7.0], [19.1, 7.0], [19.2, 7.0], [19.3, 7.0], [19.4, 7.0], [19.5, 7.0], [19.6, 7.0], [19.7, 7.0], [19.8, 7.0], [19.9, 7.0], [20.0, 7.0], [20.1, 7.0], [20.2, 7.0], [20.3, 7.0], [20.4, 7.0], [20.5, 7.0], [20.6, 7.0], [20.7, 7.0], [20.8, 7.0], [20.9, 7.0], [21.0, 7.0], [21.1, 7.0], [21.2, 7.0], [21.3, 7.0], [21.4, 7.0], [21.5, 7.0], [21.6, 8.0], [21.7, 8.0], [21.8, 8.0], [21.9, 8.0], [22.0, 8.0], [22.1, 8.0], [22.2, 8.0], [22.3, 8.0], [22.4, 8.0], [22.5, 8.0], [22.6, 8.0], [22.7, 8.0], [22.8, 8.0], [22.9, 8.0], [23.0, 8.0], [23.1, 8.0], [23.2, 8.0], [23.3, 8.0], [23.4, 8.0], [23.5, 8.0], [23.6, 8.0], [23.7, 8.0], [23.8, 8.0], [23.9, 8.0], [24.0, 8.0], [24.1, 8.0], [24.2, 8.0], [24.3, 8.0], [24.4, 8.0], [24.5, 8.0], [24.6, 8.0], [24.7, 8.0], [24.8, 8.0], [24.9, 8.0], [25.0, 8.0], [25.1, 8.0], [25.2, 8.0], [25.3, 8.0], [25.4, 8.0], [25.5, 8.0], [25.6, 8.0], [25.7, 8.0], [25.8, 8.0], [25.9, 8.0], [26.0, 8.0], [26.1, 8.0], [26.2, 8.0], [26.3, 8.0], [26.4, 8.0], [26.5, 8.0], [26.6, 8.0], [26.7, 8.0], [26.8, 8.0], [26.9, 8.0], [27.0, 8.0], [27.1, 8.0], [27.2, 8.0], [27.3, 8.0], [27.4, 8.0], [27.5, 8.0], [27.6, 8.0], [27.7, 8.0], [27.8, 8.0], [27.9, 8.0], [28.0, 8.0], [28.1, 8.0], [28.2, 8.0], [28.3, 8.0], [28.4, 8.0], [28.5, 8.0], [28.6, 8.0], [28.7, 8.0], [28.8, 8.0], [28.9, 8.0], [29.0, 8.0], [29.1, 8.0], [29.2, 8.0], [29.3, 8.0], [29.4, 8.0], [29.5, 8.0], [29.6, 8.0], [29.7, 8.0], [29.8, 8.0], [29.9, 8.0], [30.0, 8.0], [30.1, 8.0], [30.2, 8.0], [30.3, 8.0], [30.4, 8.0], [30.5, 8.0], [30.6, 8.0], [30.7, 8.0], [30.8, 8.0], [30.9, 8.0], [31.0, 8.0], [31.1, 8.0], [31.2, 8.0], [31.3, 8.0], [31.4, 8.0], [31.5, 8.0], [31.6, 8.0], [31.7, 8.0], [31.8, 8.0], [31.9, 8.0], [32.0, 8.0], [32.1, 8.0], [32.2, 8.0], [32.3, 8.0], [32.4, 8.0], [32.5, 8.0], [32.6, 8.0], [32.7, 8.0], [32.8, 8.0], [32.9, 8.0], [33.0, 8.0], [33.1, 8.0], [33.2, 8.0], [33.3, 8.0], [33.4, 8.0], [33.5, 8.0], [33.6, 8.0], [33.7, 8.0], [33.8, 8.0], [33.9, 8.0], [34.0, 8.0], [34.1, 8.0], [34.2, 8.0], [34.3, 8.0], [34.4, 8.0], [34.5, 8.0], [34.6, 8.0], [34.7, 8.0], [34.8, 8.0], [34.9, 8.0], [35.0, 8.0], [35.1, 8.0], [35.2, 8.0], [35.3, 8.0], [35.4, 8.0], [35.5, 8.0], [35.6, 8.0], [35.7, 8.0], [35.8, 8.0], [35.9, 8.0], [36.0, 8.0], [36.1, 8.0], [36.2, 8.0], [36.3, 8.0], [36.4, 8.0], [36.5, 8.0], [36.6, 8.0], [36.7, 8.0], [36.8, 8.0], [36.9, 8.0], [37.0, 8.0], [37.1, 8.0], [37.2, 8.0], [37.3, 8.0], [37.4, 8.0], [37.5, 8.0], [37.6, 8.0], [37.7, 8.0], [37.8, 8.0], [37.9, 8.0], [38.0, 8.0], [38.1, 9.0], [38.2, 9.0], [38.3, 9.0], [38.4, 9.0], [38.5, 9.0], [38.6, 9.0], [38.7, 9.0], [38.8, 9.0], [38.9, 9.0], [39.0, 9.0], [39.1, 9.0], [39.2, 9.0], [39.3, 9.0], [39.4, 9.0], [39.5, 9.0], [39.6, 9.0], [39.7, 9.0], [39.8, 9.0], [39.9, 9.0], [40.0, 9.0], [40.1, 9.0], [40.2, 9.0], [40.3, 9.0], [40.4, 9.0], [40.5, 9.0], [40.6, 9.0], [40.7, 9.0], [40.8, 9.0], [40.9, 9.0], [41.0, 9.0], [41.1, 9.0], [41.2, 9.0], [41.3, 9.0], [41.4, 9.0], [41.5, 9.0], [41.6, 9.0], [41.7, 9.0], [41.8, 9.0], [41.9, 9.0], [42.0, 9.0], [42.1, 9.0], [42.2, 9.0], [42.3, 9.0], [42.4, 9.0], [42.5, 9.0], [42.6, 9.0], [42.7, 9.0], [42.8, 9.0], [42.9, 9.0], [43.0, 9.0], [43.1, 9.0], [43.2, 9.0], [43.3, 9.0], [43.4, 9.0], [43.5, 9.0], [43.6, 9.0], [43.7, 9.0], [43.8, 9.0], [43.9, 9.0], [44.0, 9.0], [44.1, 9.0], [44.2, 9.0], [44.3, 10.0], [44.4, 10.0], [44.5, 10.0], [44.6, 10.0], [44.7, 10.0], [44.8, 10.0], [44.9, 10.0], [45.0, 10.0], [45.1, 10.0], [45.2, 10.0], [45.3, 10.0], [45.4, 10.0], [45.5, 10.0], [45.6, 10.0], [45.7, 10.0], [45.8, 10.0], [45.9, 10.0], [46.0, 10.0], [46.1, 10.0], [46.2, 10.0], [46.3, 10.0], [46.4, 10.0], [46.5, 10.0], [46.6, 10.0], [46.7, 10.0], [46.8, 10.0], [46.9, 10.0], [47.0, 10.0], [47.1, 10.0], [47.2, 10.0], [47.3, 10.0], [47.4, 10.0], [47.5, 10.0], [47.6, 11.0], [47.7, 11.0], [47.8, 11.0], [47.9, 11.0], [48.0, 11.0], [48.1, 11.0], [48.2, 11.0], [48.3, 11.0], [48.4, 11.0], [48.5, 11.0], [48.6, 11.0], [48.7, 11.0], [48.8, 11.0], [48.9, 11.0], [49.0, 11.0], [49.1, 11.0], [49.2, 11.0], [49.3, 11.0], [49.4, 11.0], [49.5, 11.0], [49.6, 12.0], [49.7, 12.0], [49.8, 12.0], [49.9, 12.0], [50.0, 12.0], [50.1, 12.0], [50.2, 12.0], [50.3, 12.0], [50.4, 12.0], [50.5, 12.0], [50.6, 12.0], [50.7, 12.0], [50.8, 12.0], [50.9, 12.0], [51.0, 12.0], [51.1, 12.0], [51.2, 13.0], [51.3, 13.0], [51.4, 13.0], [51.5, 13.0], [51.6, 13.0], [51.7, 13.0], [51.8, 13.0], [51.9, 13.0], [52.0, 13.0], [52.1, 13.0], [52.2, 13.0], [52.3, 14.0], [52.4, 14.0], [52.5, 14.0], [52.6, 14.0], [52.7, 14.0], [52.8, 14.0], [52.9, 14.0], [53.0, 14.0], [53.1, 14.0], [53.2, 15.0], [53.3, 15.0], [53.4, 15.0], [53.5, 15.0], [53.6, 15.0], [53.7, 15.0], [53.8, 16.0], [53.9, 16.0], [54.0, 16.0], [54.1, 16.0], [54.2, 16.0], [54.3, 17.0], [54.4, 17.0], [54.5, 17.0], [54.6, 17.0], [54.7, 17.0], [54.8, 18.0], [54.9, 18.0], [55.0, 18.0], [55.1, 18.0], [55.2, 19.0], [55.3, 19.0], [55.4, 19.0], [55.5, 20.0], [55.6, 20.0], [55.7, 21.0], [55.8, 21.0], [55.9, 21.0], [56.0, 22.0], [56.1, 22.0], [56.2, 23.0], [56.3, 23.0], [56.4, 24.0], [56.5, 25.0], [56.6, 25.0], [56.7, 26.0], [56.8, 27.0], [56.9, 28.0], [57.0, 29.0], [57.1, 30.0], [57.2, 31.0], [57.3, 31.0], [57.4, 32.0], [57.5, 33.0], [57.6, 34.0], [57.7, 35.0], [57.8, 36.0], [57.9, 37.0], [58.0, 38.0], [58.1, 39.0], [58.2, 40.0], [58.3, 41.0], [58.4, 42.0], [58.5, 43.0], [58.6, 44.0], [58.7, 45.0], [58.8, 46.0], [58.9, 47.0], [59.0, 48.0], [59.1, 49.0], [59.2, 49.0], [59.3, 50.0], [59.4, 51.0], [59.5, 52.0], [59.6, 53.0], [59.7, 54.0], [59.8, 55.0], [59.9, 56.0], [60.0, 57.0], [60.1, 58.0], [60.2, 59.0], [60.3, 60.0], [60.4, 61.0], [60.5, 62.0], [60.6, 63.0], [60.7, 64.0], [60.8, 65.0], [60.9, 66.0], [61.0, 67.0], [61.1, 68.0], [61.2, 69.0], [61.3, 70.0], [61.4, 71.0], [61.5, 72.0], [61.6, 73.0], [61.7, 74.0], [61.8, 75.0], [61.9, 76.0], [62.0, 77.0], [62.1, 79.0], [62.2, 80.0], [62.3, 81.0], [62.4, 82.0], [62.5, 83.0], [62.6, 84.0], [62.7, 85.0], [62.8, 86.0], [62.9, 87.0], [63.0, 88.0], [63.1, 89.0], [63.2, 90.0], [63.3, 91.0], [63.4, 92.0], [63.5, 93.0], [63.6, 94.0], [63.7, 95.0], [63.8, 96.0], [63.9, 98.0], [64.0, 98.0], [64.1, 99.0], [64.2, 101.0], [64.3, 101.0], [64.4, 102.0], [64.5, 103.0], [64.6, 104.0], [64.7, 106.0], [64.8, 107.0], [64.9, 108.0], [65.0, 109.0], [65.1, 111.0], [65.2, 112.0], [65.3, 113.0], [65.4, 114.0], [65.5, 115.0], [65.6, 116.0], [65.7, 118.0], [65.8, 119.0], [65.9, 120.0], [66.0, 121.0], [66.1, 123.0], [66.2, 124.0], [66.3, 125.0], [66.4, 127.0], [66.5, 128.0], [66.6, 130.0], [66.7, 132.0], [66.8, 134.0], [66.9, 136.0], [67.0, 137.0], [67.1, 139.0], [67.2, 140.0], [67.3, 142.0], [67.4, 144.0], [67.5, 145.0], [67.6, 147.0], [67.7, 149.0], [67.8, 150.0], [67.9, 152.0], [68.0, 155.0], [68.1, 157.0], [68.2, 158.0], [68.3, 161.0], [68.4, 163.0], [68.5, 165.0], [68.6, 167.0], [68.7, 169.0], [68.8, 171.0], [68.9, 174.0], [69.0, 176.0], [69.1, 178.0], [69.2, 180.0], [69.3, 182.0], [69.4, 185.0], [69.5, 187.0], [69.6, 189.0], [69.7, 192.0], [69.8, 194.0], [69.9, 196.0], [70.0, 199.0], [70.1, 200.0], [70.2, 202.0], [70.3, 204.0], [70.4, 206.0], [70.5, 207.0], [70.6, 209.0], [70.7, 211.0], [70.8, 213.0], [70.9, 214.0], [71.0, 216.0], [71.1, 217.0], [71.2, 219.0], [71.3, 221.0], [71.4, 223.0], [71.5, 225.0], [71.6, 227.0], [71.7, 229.0], [71.8, 230.0], [71.9, 232.0], [72.0, 233.0], [72.1, 234.0], [72.2, 235.0], [72.3, 236.0], [72.4, 237.0], [72.5, 239.0], [72.6, 240.0], [72.7, 242.0], [72.8, 243.0], [72.9, 244.0], [73.0, 246.0], [73.1, 247.0], [73.2, 248.0], [73.3, 249.0], [73.4, 250.0], [73.5, 251.0], [73.6, 252.0], [73.7, 253.0], [73.8, 255.0], [73.9, 256.0], [74.0, 257.0], [74.1, 258.0], [74.2, 259.0], [74.3, 260.0], [74.4, 262.0], [74.5, 263.0], [74.6, 264.0], [74.7, 265.0], [74.8, 266.0], [74.9, 268.0], [75.0, 269.0], [75.1, 270.0], [75.2, 272.0], [75.3, 273.0], [75.4, 275.0], [75.5, 276.0], [75.6, 277.0], [75.7, 279.0], [75.8, 280.0], [75.9, 281.0], [76.0, 283.0], [76.1, 284.0], [76.2, 285.0], [76.3, 287.0], [76.4, 288.0], [76.5, 290.0], [76.6, 291.0], [76.7, 293.0], [76.8, 294.0], [76.9, 296.0], [77.0, 297.0], [77.1, 299.0], [77.2, 300.0], [77.3, 302.0], [77.4, 303.0], [77.5, 305.0], [77.6, 307.0], [77.7, 309.0], [77.8, 311.0], [77.9, 313.0], [78.0, 315.0], [78.1, 317.0], [78.2, 319.0], [78.3, 321.0], [78.4, 324.0], [78.5, 326.0], [78.6, 328.0], [78.7, 331.0], [78.8, 333.0], [78.9, 336.0], [79.0, 339.0], [79.1, 342.0], [79.2, 346.0], [79.3, 350.0], [79.4, 353.0], [79.5, 357.0], [79.6, 360.0], [79.7, 364.0], [79.8, 367.0], [79.9, 371.0], [80.0, 374.0], [80.1, 378.0], [80.2, 382.0], [80.3, 385.0], [80.4, 388.0], [80.5, 391.0], [80.6, 396.0], [80.7, 401.0], [80.8, 405.0], [80.9, 409.0], [81.0, 413.0], [81.1, 415.0], [81.2, 420.0], [81.3, 423.0], [81.4, 427.0], [81.5, 431.0], [81.6, 435.0], [81.7, 439.0], [81.8, 443.0], [81.9, 447.0], [82.0, 450.0], [82.1, 453.0], [82.2, 457.0], [82.3, 461.0], [82.4, 465.0], [82.5, 468.0], [82.6, 472.0], [82.7, 477.0], [82.8, 480.0], [82.9, 484.0], [83.0, 488.0], [83.1, 494.0], [83.2, 499.0], [83.3, 504.0], [83.4, 508.0], [83.5, 512.0], [83.6, 517.0], [83.7, 522.0], [83.8, 525.0], [83.9, 527.0], [84.0, 529.0], [84.1, 530.0], [84.2, 531.0], [84.3, 533.0], [84.4, 534.0], [84.5, 535.0], [84.6, 536.0], [84.7, 537.0], [84.8, 538.0], [84.9, 539.0], [85.0, 539.0], [85.1, 540.0], [85.2, 541.0], [85.3, 541.0], [85.4, 542.0], [85.5, 542.0], [85.6, 543.0], [85.7, 543.0], [85.8, 544.0], [85.9, 544.0], [86.0, 545.0], [86.1, 545.0], [86.2, 546.0], [86.3, 546.0], [86.4, 546.0], [86.5, 547.0], [86.6, 547.0], [86.7, 548.0], [86.8, 548.0], [86.9, 549.0], [87.0, 549.0], [87.1, 550.0], [87.2, 550.0], [87.3, 551.0], [87.4, 551.0], [87.5, 552.0], [87.6, 552.0], [87.7, 553.0], [87.8, 553.0], [87.9, 553.0], [88.0, 554.0], [88.1, 554.0], [88.2, 555.0], [88.3, 555.0], [88.4, 556.0], [88.5, 556.0], [88.6, 557.0], [88.7, 557.0], [88.8, 557.0], [88.9, 558.0], [89.0, 558.0], [89.1, 558.0], [89.2, 559.0], [89.3, 559.0], [89.4, 560.0], [89.5, 560.0], [89.6, 560.0], [89.7, 561.0], [89.8, 561.0], [89.9, 562.0], [90.0, 562.0], [90.1, 563.0], [90.2, 564.0], [90.3, 564.0], [90.4, 565.0], [90.5, 565.0], [90.6, 566.0], [90.7, 567.0], [90.8, 568.0], [90.9, 569.0], [91.0, 569.0], [91.1, 570.0], [91.2, 571.0], [91.3, 572.0], [91.4, 572.0], [91.5, 573.0], [91.6, 574.0], [91.7, 574.0], [91.8, 575.0], [91.9, 576.0], [92.0, 576.0], [92.1, 577.0], [92.2, 577.0], [92.3, 578.0], [92.4, 579.0], [92.5, 580.0], [92.6, 581.0], [92.7, 582.0], [92.8, 583.0], [92.9, 585.0], [93.0, 586.0], [93.1, 587.0], [93.2, 588.0], [93.3, 589.0], [93.4, 590.0], [93.5, 591.0], [93.6, 592.0], [93.7, 593.0], [93.8, 594.0], [93.9, 596.0], [94.0, 597.0], [94.1, 599.0], [94.2, 601.0], [94.3, 602.0], [94.4, 604.0], [94.5, 605.0], [94.6, 607.0], [94.7, 608.0], [94.8, 610.0], [94.9, 612.0], [95.0, 614.0], [95.1, 617.0], [95.2, 620.0], [95.3, 622.0], [95.4, 624.0], [95.5, 626.0], [95.6, 630.0], [95.7, 634.0], [95.8, 637.0], [95.9, 640.0], [96.0, 644.0], [96.1, 651.0], [96.2, 658.0], [96.3, 670.0], [96.4, 683.0], [96.5, 693.0], [96.6, 703.0], [96.7, 721.0], [96.8, 740.0], [96.9, 760.0], [97.0, 779.0], [97.1, 799.0], [97.2, 825.0], [97.3, 849.0], [97.4, 878.0], [97.5, 907.0], [97.6, 945.0], [97.7, 990.0], [97.8, 1035.0], [97.9, 1075.0], [98.0, 1119.0], [98.1, 1178.0], [98.2, 1243.0], [98.3, 1354.0], [98.4, 1449.0], [98.5, 1764.0], [98.6, 2108.0], [98.7, 2437.0], [98.8, 2855.0], [98.9, 3305.0], [99.0, 3902.0], [99.1, 5056.0], [99.2, 6138.0], [99.3, 6923.0], [99.4, 8034.0], [99.5, 9311.0], [99.6, 10003.0], [99.7, 10008.0], [99.8, 10015.0], [99.9, 10297.0]], "isOverall": false, "label": "POST /note/detail", "isController": false}], "supportsControllersDiscrimination": true, "maxX": 100.0, "title": "Response Time Percentiles"}},
        getOptions: function() {
            return {
                series: {
                    points: { show: false }
                },
                legend: {
                    noColumns: 2,
                    show: true,
                    container: '#legendResponseTimePercentiles'
                },
                xaxis: {
                    tickDecimals: 1,
                    axisLabel: "Percentiles",
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                yaxis: {
                    axisLabel: "Percentile value in ms",
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20
                },
                grid: {
                    hoverable: true // IMPORTANT! this is needed for tooltip to
                                    // work
                },
                tooltip: true,
                tooltipOpts: {
                    content: "%s : %x.2 percentile was %y ms"
                },
                selection: { mode: "xy" },
            };
        },
        createGraph: function() {
            var data = this.data;
            var dataset = prepareData(data.result.series, $("#choicesResponseTimePercentiles"));
            var options = this.getOptions();
            prepareOptions(options, data);
            $.plot($("#flotResponseTimesPercentiles"), dataset, options);
            // setup overview
            $.plot($("#overviewResponseTimesPercentiles"), dataset, prepareOverviewOptions(options));
        }
};

/**
 * @param elementId Id of element where we display message
 */
function setEmptyGraph(elementId) {
    $(function() {
        $(elementId).text("No graph series with filter="+seriesFilter);
    });
}

// Response times percentiles
function refreshResponseTimePercentiles() {
    var infos = responseTimePercentilesInfos;
    prepareSeries(infos.data);
    if(infos.data.result.series.length == 0) {
        setEmptyGraph("#bodyResponseTimePercentiles");
        return;
    }
    if (isGraph($("#flotResponseTimesPercentiles"))){
        infos.createGraph();
    } else {
        var choiceContainer = $("#choicesResponseTimePercentiles");
        createLegend(choiceContainer, infos);
        infos.createGraph();
        setGraphZoomable("#flotResponseTimesPercentiles", "#overviewResponseTimesPercentiles");
        $('#bodyResponseTimePercentiles .legendColorBox > div').each(function(i){
            $(this).clone().prependTo(choiceContainer.find("li").eq(i));
        });
    }
}

var responseTimeDistributionInfos = {
        data: {"result": {"minY": 1.0, "minX": 0.0, "maxY": 56056.0, "series": [{"data": [[0.0, 56056.0], [100.0, 5205.0], [200.0, 6198.0], [300.0, 3096.0], [400.0, 2215.0], [500.0, 9536.0], [600.0, 2137.0], [700.0, 471.0], [800.0, 323.0], [900.0, 216.0], [1000.0, 208.0], [1100.0, 152.0], [1200.0, 111.0], [1300.0, 77.0], [1400.0, 67.0], [1500.0, 27.0], [1600.0, 28.0], [1700.0, 17.0], [1800.0, 11.0], [1900.0, 20.0], [2000.0, 45.0], [2100.0, 72.0], [2200.0, 6.0], [2300.0, 12.0], [2400.0, 19.0], [2500.0, 13.0], [2600.0, 18.0], [2800.0, 23.0], [2700.0, 28.0], [2900.0, 14.0], [3000.0, 13.0], [3100.0, 20.0], [3200.0, 28.0], [3300.0, 17.0], [3400.0, 15.0], [3500.0, 6.0], [3700.0, 15.0], [3600.0, 14.0], [3800.0, 20.0], [3900.0, 13.0], [4000.0, 7.0], [4100.0, 5.0], [4200.0, 3.0], [4300.0, 6.0], [4400.0, 6.0], [4500.0, 8.0], [4600.0, 4.0], [4700.0, 13.0], [4800.0, 9.0], [4900.0, 12.0], [5100.0, 4.0], [5000.0, 6.0], [5300.0, 8.0], [5200.0, 7.0], [5600.0, 12.0], [5400.0, 9.0], [5500.0, 5.0], [5700.0, 8.0], [5800.0, 5.0], [5900.0, 5.0], [6100.0, 20.0], [6000.0, 11.0], [6200.0, 10.0], [6300.0, 14.0], [6400.0, 13.0], [6500.0, 8.0], [6600.0, 11.0], [6800.0, 9.0], [6900.0, 10.0], [6700.0, 11.0], [7000.0, 5.0], [7100.0, 8.0], [7400.0, 6.0], [7300.0, 6.0], [7200.0, 11.0], [7500.0, 7.0], [7600.0, 7.0], [7900.0, 11.0], [7800.0, 9.0], [7700.0, 4.0], [8000.0, 15.0], [8100.0, 7.0], [8400.0, 10.0], [8200.0, 5.0], [8300.0, 12.0], [8700.0, 8.0], [8600.0, 4.0], [8500.0, 8.0], [8800.0, 10.0], [9200.0, 3.0], [9000.0, 1.0], [8900.0, 6.0], [9100.0, 3.0], [9500.0, 5.0], [9400.0, 6.0], [9300.0, 8.0], [9600.0, 4.0], [9700.0, 2.0], [10000.0, 233.0], [9900.0, 7.0], [9800.0, 6.0], [10100.0, 5.0], [10200.0, 76.0], [10300.0, 27.0], [10400.0, 11.0], [10600.0, 7.0], [10500.0, 25.0], [10800.0, 3.0], [10900.0, 2.0], [11000.0, 4.0], [11100.0, 6.0], [11200.0, 1.0]], "isOverall": false, "label": "POST /note/detail", "isController": false}], "supportsControllersDiscrimination": true, "granularity": 100, "maxX": 11200.0, "title": "Response Time Distribution"}},
        getOptions: function() {
            var granularity = this.data.result.granularity;
            return {
                legend: {
                    noColumns: 2,
                    show: true,
                    container: '#legendResponseTimeDistribution'
                },
                xaxis:{
                    axisLabel: "Response times in ms",
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                yaxis: {
                    axisLabel: "Number of responses",
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                bars : {
                    show: true,
                    barWidth: this.data.result.granularity
                },
                grid: {
                    hoverable: true // IMPORTANT! this is needed for tooltip to
                                    // work
                },
                tooltip: true,
                tooltipOpts: {
                    content: function(label, xval, yval, flotItem){
                        return yval + " responses for " + label + " were between " + xval + " and " + (xval + granularity) + " ms";
                    }
                }
            };
        },
        createGraph: function() {
            var data = this.data;
            var options = this.getOptions();
            prepareOptions(options, data);
            $.plot($("#flotResponseTimeDistribution"), prepareData(data.result.series, $("#choicesResponseTimeDistribution")), options);
        }

};

// Response time distribution
function refreshResponseTimeDistribution() {
    var infos = responseTimeDistributionInfos;
    prepareSeries(infos.data);
    if(infos.data.result.series.length == 0) {
        setEmptyGraph("#bodyResponseTimeDistribution");
        return;
    }
    if (isGraph($("#flotResponseTimeDistribution"))){
        infos.createGraph();
    }else{
        var choiceContainer = $("#choicesResponseTimeDistribution");
        createLegend(choiceContainer, infos);
        infos.createGraph();
        $('#footerResponseTimeDistribution .legendColorBox > div').each(function(i){
            $(this).clone().prependTo(choiceContainer.find("li").eq(i));
        });
    }
};


var syntheticResponseTimeDistributionInfos = {
        data: {"result": {"minY": 791.0, "minX": 0.0, "ticks": [[0, "Requests having \nresponse time <= 500ms"], [1, "Requests having \nresponse time > 500ms and <= 1,500ms"], [2, "Requests having \nresponse time > 1,500ms"], [3, "Requests in error"]], "maxY": 60800.0, "series": [{"data": [[0.0, 60800.0]], "color": "#9ACD32", "isOverall": false, "label": "Requests having \nresponse time <= 500ms", "isController": false}, {"data": [[1.0, 2624.0]], "color": "yellow", "isOverall": false, "label": "Requests having \nresponse time > 500ms and <= 1,500ms", "isController": false}, {"data": [[2.0, 791.0]], "color": "orange", "isOverall": false, "label": "Requests having \nresponse time > 1,500ms", "isController": false}, {"data": [[3.0, 23230.0]], "color": "#FF6347", "isOverall": false, "label": "Requests in error", "isController": false}], "supportsControllersDiscrimination": false, "maxX": 3.0, "title": "Synthetic Response Times Distribution"}},
        getOptions: function() {
            return {
                legend: {
                    noColumns: 2,
                    show: true,
                    container: '#legendSyntheticResponseTimeDistribution'
                },
                xaxis:{
                    axisLabel: "Response times ranges",
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                    tickLength:0,
                    min:-0.5,
                    max:3.5
                },
                yaxis: {
                    axisLabel: "Number of responses",
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                bars : {
                    show: true,
                    align: "center",
                    barWidth: 0.25,
                    fill:.75
                },
                grid: {
                    hoverable: true // IMPORTANT! this is needed for tooltip to
                                    // work
                },
                tooltip: true,
                tooltipOpts: {
                    content: function(label, xval, yval, flotItem){
                        return yval + " " + label;
                    }
                }
            };
        },
        createGraph: function() {
            var data = this.data;
            var options = this.getOptions();
            prepareOptions(options, data);
            options.xaxis.ticks = data.result.ticks;
            $.plot($("#flotSyntheticResponseTimeDistribution"), prepareData(data.result.series, $("#choicesSyntheticResponseTimeDistribution")), options);
        }

};

// Response time distribution
function refreshSyntheticResponseTimeDistribution() {
    var infos = syntheticResponseTimeDistributionInfos;
    prepareSeries(infos.data, true);
    if (isGraph($("#flotSyntheticResponseTimeDistribution"))){
        infos.createGraph();
    }else{
        var choiceContainer = $("#choicesSyntheticResponseTimeDistribution");
        createLegend(choiceContainer, infos);
        infos.createGraph();
        $('#footerSyntheticResponseTimeDistribution .legendColorBox > div').each(function(i){
            $(this).clone().prependTo(choiceContainer.find("li").eq(i));
        });
    }
};

var activeThreadsOverTimeInfos = {
        data: {"result": {"minY": 157.81275531045742, "minX": 1.79653206E12, "maxY": 200.0, "series": [{"data": [[1.79653218E12, 192.49736644093295], [1.79653206E12, 157.81275531045742], [1.79653212E12, 200.0]], "isOverall": false, "label": "note-detail 线程组", "isController": false}], "supportsControllersDiscrimination": false, "granularity": 60000, "maxX": 1.79653218E12, "title": "Active Threads Over Time"}},
        getOptions: function() {
            return {
                series: {
                    stack: true,
                    lines: {
                        show: true,
                        fill: true
                    },
                    points: {
                        show: true
                    }
                },
                xaxis: {
                    mode: "time",
                    timeformat: getTimeFormat(this.data.result.granularity),
                    axisLabel: getElapsedTimeLabel(this.data.result.granularity),
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                yaxis: {
                    axisLabel: "Number of active threads",
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20
                },
                legend: {
                    noColumns: 6,
                    show: true,
                    container: '#legendActiveThreadsOverTime'
                },
                grid: {
                    hoverable: true // IMPORTANT! this is needed for tooltip to
                                    // work
                },
                selection: {
                    mode: 'xy'
                },
                tooltip: true,
                tooltipOpts: {
                    content: "%s : At %x there were %y active threads"
                }
            };
        },
        createGraph: function() {
            var data = this.data;
            var dataset = prepareData(data.result.series, $("#choicesActiveThreadsOverTime"));
            var options = this.getOptions();
            prepareOptions(options, data);
            $.plot($("#flotActiveThreadsOverTime"), dataset, options);
            // setup overview
            $.plot($("#overviewActiveThreadsOverTime"), dataset, prepareOverviewOptions(options));
        }
};

// Active Threads Over Time
function refreshActiveThreadsOverTime(fixTimestamps) {
    var infos = activeThreadsOverTimeInfos;
    prepareSeries(infos.data);
    if(fixTimestamps) {
        fixTimeStamps(infos.data.result.series, 28800000);
    }
    if(isGraph($("#flotActiveThreadsOverTime"))) {
        infos.createGraph();
    }else{
        var choiceContainer = $("#choicesActiveThreadsOverTime");
        createLegend(choiceContainer, infos);
        infos.createGraph();
        setGraphZoomable("#flotActiveThreadsOverTime", "#overviewActiveThreadsOverTime");
        $('#footerActiveThreadsOverTime .legendColorBox > div').each(function(i){
            $(this).clone().prependTo(choiceContainer.find("li").eq(i));
        });
    }
};

var timeVsThreadsInfos = {
        data: {"result": {"minY": 12.98095238095238, "minX": 1.0, "maxY": 2373.0, "series": [{"data": [[2.0, 1301.0], [3.0, 2373.0], [4.0, 216.3846153846154], [5.0, 72.78260869565217], [6.0, 74.27777777777777], [7.0, 69.11764705882354], [8.0, 365.2307692307692], [9.0, 2015.3333333333333], [10.0, 79.60194174757281], [11.0, 67.62280701754386], [12.0, 70.91525423728814], [13.0, 74.57377049180329], [14.0, 80.28333333333333], [15.0, 64.29220779220779], [16.0, 68.05882352941175], [17.0, 71.81481481481482], [18.0, 295.8205128205128], [19.0, 498.15999999999997], [20.0, 14.70555555555556], [21.0, 13.040201005025118], [22.0, 15.775510204081638], [23.0, 12.98095238095238], [24.0, 13.769696969696968], [25.0, 18.771573604060915], [26.0, 16.751351351351353], [27.0, 16.860215053763437], [28.0, 34.875], [29.0, 169.95238095238093], [30.0, 29.916201117318437], [31.0, 19.29255319148935], [32.0, 19.78857142857143], [33.0, 22.619883040935676], [34.0, 16.968586387434556], [35.0, 22.085427135678398], [36.0, 20.000000000000007], [37.0, 21.75742574257425], [38.0, 34.04], [39.0, 221.6], [40.0, 51.721311475409856], [41.0, 22.017543859649123], [42.0, 26.250000000000014], [43.0, 24.72248803827751], [44.0, 27.580645161290313], [45.0, 30.1849710982659], [46.0, 32.68750000000001], [47.0, 28.876543209876534], [48.0, 48.09322033898305], [49.0, 588.0], [50.0, 133.33962264150944], [51.0, 41.933333333333366], [52.0, 33.8616352201258], [53.0, 37.54320987654321], [54.0, 34.11764705882353], [55.0, 29.451612903225804], [56.0, 41.58865248226952], [57.0, 40.70807453416149], [58.0, 51.409090909090914], [59.0, 561.0], [60.0, 214.28124999999997], [61.0, 94.07936507936509], [62.0, 51.53987730061349], [63.0, 46.42038216560509], [64.0, 41.93902439024391], [65.0, 37.583333333333336], [66.0, 83.32258064516128], [67.0, 101.5875], [68.0, 48.86538461538461], [69.0, 346.5], [71.0, 155.6375838926175], [70.0, 575.0], [72.0, 50.70810810810812], [73.0, 46.09150326797386], [74.0, 46.462500000000006], [75.0, 56.86309523809524], [76.0, 50.591836734693885], [77.0, 68.30967741935483], [78.0, 99.33050847457629], [79.0, 555.0], [80.0, 87.23232323232324], [81.0, 74.33879781420767], [82.0, 47.00840336134453], [83.0, 74.81250000000001], [84.0, 50.10967741935484], [85.0, 51.46385542168674], [86.0, 51.85955056179771], [87.0, 60.35294117647058], [88.0, 55.765306122448976], [89.0, 96.0423728813559], [90.0, 56.01123595505618], [91.0, 55.922155688622766], [92.0, 45.0880503144654], [93.0, 115.50256410256412], [94.0, 57.99393939393942], [95.0, 70.96236559139784], [96.0, 63.54601226993865], [97.0, 50.27966101694916], [98.0, 66.59558823529412], [99.0, 67.22485207100593], [100.0, 61.861445783132545], [101.0, 69.28662420382165], [102.0, 77.4014598540146], [103.0, 60.899999999999984], [104.0, 82.44000000000001], [105.0, 96.5850340136055], [106.0, 49.85057471264366], [107.0, 70.35751295336783], [108.0, 60.66929133858267], [109.0, 91.65441176470588], [110.0, 68.50967741935482], [111.0, 70.03680981595092], [112.0, 70.6149732620321], [113.0, 71.54814814814814], [114.0, 98.74556213017752], [115.0, 43.93846153846155], [116.0, 131.80392156862746], [118.0, 311.8712121212121], [119.0, 77.83333333333333], [117.0, 529.0], [120.0, 88.27027027027026], [121.0, 79.8455882352941], [122.0, 130.0252100840336], [123.0, 107.3015873015873], [124.0, 62.96694214876034], [125.0, 88.86713286713287], [126.0, 117.63698630136986], [127.0, 82.34188034188034], [128.0, 80.03401360544217], [129.0, 93.87999999999998], [130.0, 102.4565217391304], [131.0, 109.75373134328352], [132.0, 83.33766233766241], [133.0, 82.04273504273502], [134.0, 92.30215827338128], [135.0, 89.60810810810811], [136.0, 87.95061728395059], [137.0, 131.60833333333335], [138.0, 102.00719424460434], [139.0, 108.568], [140.0, 101.37007874015752], [141.0, 106.99173553719012], [142.0, 101.4357142857143], [143.0, 127.10714285714288], [144.0, 76.91803278688525], [145.0, 122.71428571428568], [146.0, 72.35714285714288], [147.0, 168.52173913043475], [148.0, 51.71818181818183], [149.0, 181.94366197183103], [150.0, 171.48299319727894], [151.0, 75.68807339449543], [152.0, 113.38775510204086], [153.0, 142.88513513513507], [154.0, 124.6793893129771], [155.0, 107.45588235294113], [156.0, 95.26174496644293], [157.0, 117.05555555555547], [158.0, 119.0320512820513], [159.0, 103.71428571428574], [160.0, 117.32191780821918], [161.0, 66.56626506024098], [162.0, 123.18705035971226], [163.0, 145.11510791366905], [164.0, 158.17293233082697], [165.0, 71.64210526315792], [166.0, 165.65040650406502], [167.0, 147.41176470588235], [168.0, 92.05882352941174], [169.0, 194.90265486725673], [170.0, 117.188679245283], [171.0, 84.3904761904762], [172.0, 146.44966442953032], [173.0, 146.12903225806454], [174.0, 175.43749999999994], [175.0, 188.43835616438355], [176.0, 138.2038834951456], [177.0, 156.70454545454547], [178.0, 113.59060402684563], [179.0, 111.44067796610167], [180.0, 127.21428571428574], [181.0, 121.33898305084746], [182.0, 287.62142857142845], [183.0, 41.877192982456144], [184.0, 126.49999999999996], [185.0, 143.0916030534351], [186.0, 183.59349593495932], [187.0, 90.8540145985401], [188.0, 128.01459854014595], [189.0, 129.790909090909], [190.0, 181.264705882353], [191.0, 138.25174825174832], [192.0, 214.85882352941184], [193.0, 123.66666666666666], [194.0, 126.89915966386553], [195.0, 152.45205479452054], [196.0, 148.5703125], [197.0, 155.24285714285708], [198.0, 171.90625000000006], [199.0, 61.941176470588246], [200.0, 320.1430436885369], [1.0, 880.0]], "isOverall": false, "label": "POST /note/detail", "isController": false}, {"data": [[171.4274458230892, 251.5464349019409]], "isOverall": false, "label": "POST /note/detail-Aggregated", "isController": false}], "supportsControllersDiscrimination": true, "maxX": 200.0, "title": "Time VS Threads"}},
        getOptions: function() {
            return {
                series: {
                    lines: {
                        show: true
                    },
                    points: {
                        show: true
                    }
                },
                xaxis: {
                    axisLabel: "Number of active threads",
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                yaxis: {
                    axisLabel: "Average response times in ms",
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20
                },
                legend: { noColumns: 2,show: true, container: '#legendTimeVsThreads' },
                selection: {
                    mode: 'xy'
                },
                grid: {
                    hoverable: true // IMPORTANT! this is needed for tooltip to work
                },
                tooltip: true,
                tooltipOpts: {
                    content: "%s: At %x.2 active threads, Average response time was %y.2 ms"
                }
            };
        },
        createGraph: function() {
            var data = this.data;
            var dataset = prepareData(data.result.series, $("#choicesTimeVsThreads"));
            var options = this.getOptions();
            prepareOptions(options, data);
            $.plot($("#flotTimesVsThreads"), dataset, options);
            // setup overview
            $.plot($("#overviewTimesVsThreads"), dataset, prepareOverviewOptions(options));
        }
};

// Time vs threads
function refreshTimeVsThreads(){
    var infos = timeVsThreadsInfos;
    prepareSeries(infos.data);
    if(infos.data.result.series.length == 0) {
        setEmptyGraph("#bodyTimeVsThreads");
        return;
    }
    if(isGraph($("#flotTimesVsThreads"))){
        infos.createGraph();
    }else{
        var choiceContainer = $("#choicesTimeVsThreads");
        createLegend(choiceContainer, infos);
        infos.createGraph();
        setGraphZoomable("#flotTimesVsThreads", "#overviewTimesVsThreads");
        $('#footerTimeVsThreads .legendColorBox > div').each(function(i){
            $(this).clone().prependTo(choiceContainer.find("li").eq(i));
        });
    }
};

var bytesThroughputOverTimeInfos = {
        data : {"result": {"minY": 68.08333333333333, "minX": 1.79653206E12, "maxY": 1056392.8833333333, "series": [{"data": [[1.79653218E12, 117161.41666666667], [1.79653206E12, 1056392.8833333333], [1.79653212E12, 751407.8]], "isOverall": false, "label": "Bytes received per second", "isController": false}, {"data": [[1.79653218E12, 68.08333333333333], [1.79653206E12, 210201.91666666666], [1.79653212E12, 46099.583333333336]], "isOverall": false, "label": "Bytes sent per second", "isController": false}], "supportsControllersDiscrimination": false, "granularity": 60000, "maxX": 1.79653218E12, "title": "Bytes Throughput Over Time"}},
        getOptions : function(){
            return {
                series: {
                    lines: {
                        show: true
                    },
                    points: {
                        show: true
                    }
                },
                xaxis: {
                    mode: "time",
                    timeformat: getTimeFormat(this.data.result.granularity),
                    axisLabel: getElapsedTimeLabel(this.data.result.granularity) ,
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                yaxis: {
                    axisLabel: "Bytes / sec",
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                legend: {
                    noColumns: 2,
                    show: true,
                    container: '#legendBytesThroughputOverTime'
                },
                selection: {
                    mode: "xy"
                },
                grid: {
                    hoverable: true // IMPORTANT! this is needed for tooltip to
                                    // work
                },
                tooltip: true,
                tooltipOpts: {
                    content: "%s at %x was %y"
                }
            };
        },
        createGraph : function() {
            var data = this.data;
            var dataset = prepareData(data.result.series, $("#choicesBytesThroughputOverTime"));
            var options = this.getOptions();
            prepareOptions(options, data);
            $.plot($("#flotBytesThroughputOverTime"), dataset, options);
            // setup overview
            $.plot($("#overviewBytesThroughputOverTime"), dataset, prepareOverviewOptions(options));
        }
};

// Bytes throughput Over Time
function refreshBytesThroughputOverTime(fixTimestamps) {
    var infos = bytesThroughputOverTimeInfos;
    prepareSeries(infos.data);
    if(fixTimestamps) {
        fixTimeStamps(infos.data.result.series, 28800000);
    }
    if(isGraph($("#flotBytesThroughputOverTime"))){
        infos.createGraph();
    }else{
        var choiceContainer = $("#choicesBytesThroughputOverTime");
        createLegend(choiceContainer, infos);
        infos.createGraph();
        setGraphZoomable("#flotBytesThroughputOverTime", "#overviewBytesThroughputOverTime");
        $('#footerBytesThroughputOverTime .legendColorBox > div').each(function(i){
            $(this).clone().prependTo(choiceContainer.find("li").eq(i));
        });
    }
}

var responseTimesOverTimeInfos = {
        data: {"result": {"minY": 133.13274441721174, "minX": 1.79653206E12, "maxY": 654.1433408577878, "series": [{"data": [[1.79653218E12, 654.1433408577878], [1.79653206E12, 133.13274441721174], [1.79653212E12, 477.66276166698816]], "isOverall": false, "label": "POST /note/detail", "isController": false}], "supportsControllersDiscrimination": true, "granularity": 60000, "maxX": 1.79653218E12, "title": "Response Time Over Time"}},
        getOptions: function(){
            return {
                series: {
                    lines: {
                        show: true
                    },
                    points: {
                        show: true
                    }
                },
                xaxis: {
                    mode: "time",
                    timeformat: getTimeFormat(this.data.result.granularity),
                    axisLabel: getElapsedTimeLabel(this.data.result.granularity),
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                yaxis: {
                    axisLabel: "Average response time in ms",
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                legend: {
                    noColumns: 2,
                    show: true,
                    container: '#legendResponseTimesOverTime'
                },
                selection: {
                    mode: 'xy'
                },
                grid: {
                    hoverable: true // IMPORTANT! this is needed for tooltip to
                                    // work
                },
                tooltip: true,
                tooltipOpts: {
                    content: "%s : at %x Average response time was %y ms"
                }
            };
        },
        createGraph: function() {
            var data = this.data;
            var dataset = prepareData(data.result.series, $("#choicesResponseTimesOverTime"));
            var options = this.getOptions();
            prepareOptions(options, data);
            $.plot($("#flotResponseTimesOverTime"), dataset, options);
            // setup overview
            $.plot($("#overviewResponseTimesOverTime"), dataset, prepareOverviewOptions(options));
        }
};

// Response Times Over Time
function refreshResponseTimeOverTime(fixTimestamps) {
    var infos = responseTimesOverTimeInfos;
    prepareSeries(infos.data);
    if(infos.data.result.series.length == 0) {
        setEmptyGraph("#bodyResponseTimeOverTime");
        return;
    }
    if(fixTimestamps) {
        fixTimeStamps(infos.data.result.series, 28800000);
    }
    if(isGraph($("#flotResponseTimesOverTime"))){
        infos.createGraph();
    }else{
        var choiceContainer = $("#choicesResponseTimesOverTime");
        createLegend(choiceContainer, infos);
        infos.createGraph();
        setGraphZoomable("#flotResponseTimesOverTime", "#overviewResponseTimesOverTime");
        $('#footerResponseTimesOverTime .legendColorBox > div').each(function(i){
            $(this).clone().prependTo(choiceContainer.find("li").eq(i));
        });
    }
};

var latenciesOverTimeInfos = {
        data: {"result": {"minY": 42.087659894657634, "minX": 1.79653206E12, "maxY": 132.75794866557757, "series": [{"data": [[1.79653218E12, 42.087659894657634], [1.79653206E12, 132.75794866557757], [1.79653212E12, 98.37330516612212]], "isOverall": false, "label": "POST /note/detail", "isController": false}], "supportsControllersDiscrimination": true, "granularity": 60000, "maxX": 1.79653218E12, "title": "Latencies Over Time"}},
        getOptions: function() {
            return {
                series: {
                    lines: {
                        show: true
                    },
                    points: {
                        show: true
                    }
                },
                xaxis: {
                    mode: "time",
                    timeformat: getTimeFormat(this.data.result.granularity),
                    axisLabel: getElapsedTimeLabel(this.data.result.granularity),
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                yaxis: {
                    axisLabel: "Average response latencies in ms",
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                legend: {
                    noColumns: 2,
                    show: true,
                    container: '#legendLatenciesOverTime'
                },
                selection: {
                    mode: 'xy'
                },
                grid: {
                    hoverable: true // IMPORTANT! this is needed for tooltip to
                                    // work
                },
                tooltip: true,
                tooltipOpts: {
                    content: "%s : at %x Average latency was %y ms"
                }
            };
        },
        createGraph: function () {
            var data = this.data;
            var dataset = prepareData(data.result.series, $("#choicesLatenciesOverTime"));
            var options = this.getOptions();
            prepareOptions(options, data);
            $.plot($("#flotLatenciesOverTime"), dataset, options);
            // setup overview
            $.plot($("#overviewLatenciesOverTime"), dataset, prepareOverviewOptions(options));
        }
};

// Latencies Over Time
function refreshLatenciesOverTime(fixTimestamps) {
    var infos = latenciesOverTimeInfos;
    prepareSeries(infos.data);
    if(infos.data.result.series.length == 0) {
        setEmptyGraph("#bodyLatenciesOverTime");
        return;
    }
    if(fixTimestamps) {
        fixTimeStamps(infos.data.result.series, 28800000);
    }
    if(isGraph($("#flotLatenciesOverTime"))) {
        infos.createGraph();
    }else {
        var choiceContainer = $("#choicesLatenciesOverTime");
        createLegend(choiceContainer, infos);
        infos.createGraph();
        setGraphZoomable("#flotLatenciesOverTime", "#overviewLatenciesOverTime");
        $('#footerLatenciesOverTime .legendColorBox > div').each(function(i){
            $(this).clone().prependTo(choiceContainer.find("li").eq(i));
        });
    }
};

var connectTimeOverTimeInfos = {
        data: {"result": {"minY": 0.516578159041396, "minX": 1.79653206E12, "maxY": 561.0443942814148, "series": [{"data": [[1.79653218E12, 561.0443942814148], [1.79653206E12, 0.516578159041396], [1.79653212E12, 233.33059343191812]], "isOverall": false, "label": "POST /note/detail", "isController": false}], "supportsControllersDiscrimination": true, "granularity": 60000, "maxX": 1.79653218E12, "title": "Connect Time Over Time"}},
        getOptions: function() {
            return {
                series: {
                    lines: {
                        show: true
                    },
                    points: {
                        show: true
                    }
                },
                xaxis: {
                    mode: "time",
                    timeformat: getTimeFormat(this.data.result.granularity),
                    axisLabel: getConnectTimeLabel(this.data.result.granularity),
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                yaxis: {
                    axisLabel: "Average Connect Time in ms",
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                legend: {
                    noColumns: 2,
                    show: true,
                    container: '#legendConnectTimeOverTime'
                },
                selection: {
                    mode: 'xy'
                },
                grid: {
                    hoverable: true // IMPORTANT! this is needed for tooltip to
                                    // work
                },
                tooltip: true,
                tooltipOpts: {
                    content: "%s : at %x Average connect time was %y ms"
                }
            };
        },
        createGraph: function () {
            var data = this.data;
            var dataset = prepareData(data.result.series, $("#choicesConnectTimeOverTime"));
            var options = this.getOptions();
            prepareOptions(options, data);
            $.plot($("#flotConnectTimeOverTime"), dataset, options);
            // setup overview
            $.plot($("#overviewConnectTimeOverTime"), dataset, prepareOverviewOptions(options));
        }
};

// Connect Time Over Time
function refreshConnectTimeOverTime(fixTimestamps) {
    var infos = connectTimeOverTimeInfos;
    prepareSeries(infos.data);
    if(infos.data.result.series.length == 0) {
        setEmptyGraph("#bodyConnectTimeOverTime");
        return;
    }
    if(fixTimestamps) {
        fixTimeStamps(infos.data.result.series, 28800000);
    }
    if(isGraph($("#flotConnectTimeOverTime"))) {
        infos.createGraph();
    }else {
        var choiceContainer = $("#choicesConnectTimeOverTime");
        createLegend(choiceContainer, infos);
        infos.createGraph();
        setGraphZoomable("#flotConnectTimeOverTime", "#overviewConnectTimeOverTime");
        $('#footerConnectTimeOverTime .legendColorBox > div').each(function(i){
            $(this).clone().prependTo(choiceContainer.find("li").eq(i));
        });
    }
};

var responseTimePercentilesOverTimeInfos = {
        data: {"result": {"minY": 6.0, "minX": 1.79653206E12, "maxY": 10534.0, "series": [{"data": [[1.79653218E12, 10534.0], [1.79653206E12, 9271.0], [1.79653212E12, 9996.0]], "isOverall": false, "label": "Max", "isController": false}, {"data": [[1.79653218E12, 10001.0], [1.79653206E12, 359.0], [1.79653212E12, 9.0]], "isOverall": false, "label": "90th percentile", "isController": false}, {"data": [[1.79653218E12, 10534.0], [1.79653206E12, 4255.380000000099], [1.79653212E12, 7982.720000000005]], "isOverall": false, "label": "99th percentile", "isController": false}, {"data": [[1.79653218E12, 10534.0], [1.79653206E12, 820.0], [1.79653212E12, 13.0]], "isOverall": false, "label": "95th percentile", "isController": false}, {"data": [[1.79653218E12, 880.0], [1.79653206E12, 6.0], [1.79653212E12, 6.0]], "isOverall": false, "label": "Min", "isController": false}, {"data": [[1.79653218E12, 6158.0], [1.79653206E12, 8.0], [1.79653212E12, 7.0]], "isOverall": false, "label": "Median", "isController": false}], "supportsControllersDiscrimination": false, "granularity": 60000, "maxX": 1.79653218E12, "title": "Response Time Percentiles Over Time (successful requests only)"}},
        getOptions: function() {
            return {
                series: {
                    lines: {
                        show: true,
                        fill: true
                    },
                    points: {
                        show: true
                    }
                },
                xaxis: {
                    mode: "time",
                    timeformat: getTimeFormat(this.data.result.granularity),
                    axisLabel: getElapsedTimeLabel(this.data.result.granularity),
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                yaxis: {
                    axisLabel: "Response Time in ms",
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                legend: {
                    noColumns: 2,
                    show: true,
                    container: '#legendResponseTimePercentilesOverTime'
                },
                selection: {
                    mode: 'xy'
                },
                grid: {
                    hoverable: true // IMPORTANT! this is needed for tooltip to
                                    // work
                },
                tooltip: true,
                tooltipOpts: {
                    content: "%s : at %x Response time was %y ms"
                }
            };
        },
        createGraph: function () {
            var data = this.data;
            var dataset = prepareData(data.result.series, $("#choicesResponseTimePercentilesOverTime"));
            var options = this.getOptions();
            prepareOptions(options, data);
            $.plot($("#flotResponseTimePercentilesOverTime"), dataset, options);
            // setup overview
            $.plot($("#overviewResponseTimePercentilesOverTime"), dataset, prepareOverviewOptions(options));
        }
};

// Response Time Percentiles Over Time
function refreshResponseTimePercentilesOverTime(fixTimestamps) {
    var infos = responseTimePercentilesOverTimeInfos;
    prepareSeries(infos.data);
    if(fixTimestamps) {
        fixTimeStamps(infos.data.result.series, 28800000);
    }
    if(isGraph($("#flotResponseTimePercentilesOverTime"))) {
        infos.createGraph();
    }else {
        var choiceContainer = $("#choicesResponseTimePercentilesOverTime");
        createLegend(choiceContainer, infos);
        infos.createGraph();
        setGraphZoomable("#flotResponseTimePercentilesOverTime", "#overviewResponseTimePercentilesOverTime");
        $('#footerResponseTimePercentilesOverTime .legendColorBox > div').each(function(i){
            $(this).clone().prependTo(choiceContainer.find("li").eq(i));
        });
    }
};


var responseTimeVsRequestInfos = {
    data: {"result": {"minY": 7.0, "minX": 66.0, "maxY": 6158.0, "series": [{"data": [[516.0, 8.0], [540.0, 8.0], [526.0, 8.0], [573.0, 8.0], [640.0, 7.0], [683.0, 7.0], [711.0, 7.0], [743.0, 7.0], [745.0, 7.0], [784.0, 7.0], [831.0, 7.0], [800.0, 7.0], [816.0, 7.0], [802.0, 7.0], [854.0, 8.0], [867.0, 8.0], [866.0, 7.0], [890.0, 7.0], [920.0, 8.0], [955.0, 7.0], [938.0, 7.0], [962.0, 9.0], [971.0, 7.0], [1000.0, 39.0], [1008.0, 7.0], [1019.0, 7.0], [1011.0, 7.0], [993.0, 7.0], [1041.0, 50.0], [1058.0, 9.0], [1046.0, 9.0], [1030.0, 8.0], [1029.0, 7.0], [1055.0, 7.0], [1071.0, 7.0], [1032.0, 7.0], [1136.0, 8.0], [1106.0, 8.0], [1208.0, 10.0], [1203.0, 10.0], [1174.0, 9.0], [1188.0, 9.0], [1180.0, 8.0], [1205.0, 8.0], [1219.0, 10.0], [1226.0, 19.0], [1273.0, 10.0], [1227.0, 10.0], [1241.0, 8.0], [1300.0, 22.0], [1338.0, 14.0], [1323.0, 9.0], [1305.0, 8.0], [1311.0, 8.0], [1393.0, 18.0], [1344.0, 11.0], [1371.0, 10.0], [1497.0, 16.0], [1503.0, 13.0], [1564.0, 12.0], [1593.0, 16.0], [1614.0, 13.0], [66.0, 6158.0], [317.0, 9.0], [323.0, 8.0], [344.0, 8.0], [341.0, 8.0], [366.0, 8.0], [378.0, 8.0], [385.0, 7.0], [401.0, 8.0], [442.0, 7.0], [461.0, 7.0], [456.0, 8.0], [467.0, 7.0], [479.0, 7.0], [464.0, 8.0], [481.0, 7.0], [484.0, 7.0], [485.0, 7.0], [501.0, 7.0], [508.0, 7.0], [509.0, 7.0], [503.0, 7.0], [505.0, 7.0], [511.0, 8.0]], "isOverall": false, "label": "Successes", "isController": false}, {"data": [[516.0, 148.0], [540.0, 244.0], [526.0, 251.0], [573.0, 250.5], [640.0, 181.0], [683.0, 109.5], [711.0, 128.0], [743.0, 109.0], [745.0, 126.0], [784.0, 117.0], [831.0, 82.0], [800.0, 107.0], [816.0, 103.0], [802.0, 111.0], [854.0, 110.0], [867.0, 47.0], [866.0, 104.0], [890.0, 99.0], [955.0, 78.5], [938.0, 82.0], [971.0, 73.0], [1008.0, 80.5], [1019.0, 87.0], [1011.0, 88.0], [993.0, 79.5], [1046.0, 67.0], [1030.0, 55.0], [1029.0, 86.0], [1055.0, 79.0], [1071.0, 82.5], [1032.0, 80.0], [66.0, 573.0], [269.0, 634.0], [284.0, 613.0], [293.0, 534.0], [298.0, 547.0], [294.0, 605.0], [292.0, 606.0], [302.0, 592.0], [297.0, 625.0], [306.0, 583.0], [308.0, 576.0], [312.0, 589.0], [319.0, 562.0], [323.0, 553.0], [332.0, 547.0], [326.0, 554.0], [329.0, 546.0], [330.0, 556.5], [320.0, 558.0], [322.0, 553.0], [333.0, 543.0], [324.0, 557.0], [321.0, 558.0], [344.0, 241.0], [341.0, 287.0], [366.0, 471.0], [357.0, 556.0], [378.0, 454.0], [385.0, 278.0], [401.0, 376.0], [442.0, 251.0], [461.0, 302.0], [456.0, 321.0], [467.0, 205.0], [479.0, 278.0], [464.0, 270.5], [481.0, 231.0], [484.0, 258.0], [485.0, 268.0], [501.0, 203.5], [508.0, 183.0], [509.0, 250.0], [503.0, 260.0], [505.0, 265.0], [511.0, 281.0]], "isOverall": false, "label": "Failures", "isController": false}], "supportsControllersDiscrimination": false, "granularity": 1000, "maxX": 1614.0, "title": "Response Time Vs Request"}},
    getOptions: function() {
        return {
            series: {
                lines: {
                    show: false
                },
                points: {
                    show: true
                }
            },
            xaxis: {
                axisLabel: "Global number of requests per second",
                axisLabelUseCanvas: true,
                axisLabelFontSizePixels: 12,
                axisLabelFontFamily: 'Verdana, Arial',
                axisLabelPadding: 20,
            },
            yaxis: {
                axisLabel: "Median Response Time in ms",
                axisLabelUseCanvas: true,
                axisLabelFontSizePixels: 12,
                axisLabelFontFamily: 'Verdana, Arial',
                axisLabelPadding: 20,
            },
            legend: {
                noColumns: 2,
                show: true,
                container: '#legendResponseTimeVsRequest'
            },
            selection: {
                mode: 'xy'
            },
            grid: {
                hoverable: true // IMPORTANT! this is needed for tooltip to work
            },
            tooltip: true,
            tooltipOpts: {
                content: "%s : Median response time at %x req/s was %y ms"
            },
            colors: ["#9ACD32", "#FF6347"]
        };
    },
    createGraph: function () {
        var data = this.data;
        var dataset = prepareData(data.result.series, $("#choicesResponseTimeVsRequest"));
        var options = this.getOptions();
        prepareOptions(options, data);
        $.plot($("#flotResponseTimeVsRequest"), dataset, options);
        // setup overview
        $.plot($("#overviewResponseTimeVsRequest"), dataset, prepareOverviewOptions(options));

    }
};

// Response Time vs Request
function refreshResponseTimeVsRequest() {
    var infos = responseTimeVsRequestInfos;
    prepareSeries(infos.data);
    if (isGraph($("#flotResponseTimeVsRequest"))){
        infos.createGraph();
    }else{
        var choiceContainer = $("#choicesResponseTimeVsRequest");
        createLegend(choiceContainer, infos);
        infos.createGraph();
        setGraphZoomable("#flotResponseTimeVsRequest", "#overviewResponseTimeVsRequest");
        $('#footerResponseRimeVsRequest .legendColorBox > div').each(function(i){
            $(this).clone().prependTo(choiceContainer.find("li").eq(i));
        });
    }
};


var latenciesVsRequestInfos = {
    data: {"result": {"minY": 0.0, "minX": 66.0, "maxY": 6158.0, "series": [{"data": [[516.0, 8.0], [540.0, 7.0], [526.0, 8.0], [573.0, 8.0], [640.0, 7.0], [683.0, 7.0], [711.0, 7.0], [743.0, 7.0], [745.0, 7.0], [784.0, 7.0], [831.0, 7.0], [800.0, 7.0], [816.0, 7.0], [802.0, 7.0], [854.0, 7.0], [867.0, 8.0], [866.0, 7.0], [890.0, 7.0], [920.0, 8.0], [955.0, 7.0], [938.0, 7.0], [962.0, 9.0], [971.0, 7.0], [1000.0, 39.0], [1008.0, 7.0], [1019.0, 7.0], [1011.0, 7.0], [993.0, 7.0], [1041.0, 50.0], [1058.0, 9.0], [1046.0, 9.0], [1030.0, 8.0], [1029.0, 7.0], [1055.0, 7.0], [1071.0, 7.0], [1032.0, 7.0], [1136.0, 8.0], [1106.0, 8.0], [1208.0, 10.0], [1203.0, 10.0], [1174.0, 9.0], [1188.0, 9.0], [1180.0, 8.0], [1205.0, 8.0], [1219.0, 10.0], [1226.0, 19.0], [1273.0, 10.0], [1227.0, 10.0], [1241.0, 8.0], [1300.0, 21.5], [1338.0, 14.0], [1323.0, 9.0], [1305.0, 8.0], [1311.0, 8.0], [1393.0, 18.0], [1344.0, 10.0], [1371.0, 10.0], [1497.0, 16.0], [1503.0, 13.0], [1564.0, 12.0], [1593.0, 16.0], [1614.0, 12.0], [66.0, 6158.0], [317.0, 9.0], [323.0, 8.0], [344.0, 7.0], [341.0, 8.0], [366.0, 8.0], [378.0, 8.0], [385.0, 7.0], [401.0, 8.0], [442.0, 7.0], [461.0, 7.0], [456.0, 8.0], [467.0, 7.0], [479.0, 7.0], [464.0, 8.0], [481.0, 7.0], [484.0, 7.0], [485.0, 7.0], [501.0, 7.0], [508.0, 7.0], [509.0, 7.0], [503.0, 7.0], [505.0, 7.0], [511.0, 8.0]], "isOverall": false, "label": "Successes", "isController": false}, {"data": [[516.0, 138.0], [540.0, 0.0], [526.0, 0.0], [573.0, 0.0], [640.0, 167.0], [683.0, 98.0], [711.0, 126.0], [743.0, 106.5], [745.0, 87.0], [784.0, 113.0], [831.0, 82.0], [800.0, 100.0], [816.0, 96.0], [802.0, 104.0], [854.0, 108.5], [867.0, 47.0], [866.0, 104.0], [890.0, 96.0], [955.0, 78.5], [938.0, 80.0], [971.0, 73.0], [1008.0, 80.5], [1019.0, 80.0], [1011.0, 88.0], [993.0, 77.0], [1046.0, 66.5], [1030.0, 55.0], [1029.0, 86.0], [1055.0, 79.0], [1071.0, 82.5], [1032.0, 80.0], [66.0, 0.0], [269.0, 0.0], [284.0, 0.0], [293.0, 0.0], [298.0, 0.0], [294.0, 0.0], [292.0, 0.0], [302.0, 0.0], [297.0, 0.0], [306.0, 0.0], [308.0, 0.0], [312.0, 0.0], [319.0, 0.0], [323.0, 0.0], [332.0, 0.0], [326.0, 0.0], [329.0, 0.0], [330.0, 0.0], [320.0, 0.0], [322.0, 0.0], [333.0, 0.0], [324.0, 0.0], [321.0, 0.0], [344.0, 0.0], [341.0, 0.0], [366.0, 0.0], [357.0, 0.0], [378.0, 0.0], [385.0, 0.0], [401.0, 0.0], [442.0, 0.0], [461.0, 0.0], [456.0, 0.0], [467.0, 182.5], [479.0, 0.0], [464.0, 0.0], [481.0, 185.0], [484.0, 18.0], [485.0, 0.0], [501.0, 192.0], [508.0, 171.0], [509.0, 160.0], [503.0, 0.0], [505.0, 0.0], [511.0, 0.0]], "isOverall": false, "label": "Failures", "isController": false}], "supportsControllersDiscrimination": false, "granularity": 1000, "maxX": 1614.0, "title": "Latencies Vs Request"}},
    getOptions: function() {
        return{
            series: {
                lines: {
                    show: false
                },
                points: {
                    show: true
                }
            },
            xaxis: {
                axisLabel: "Global number of requests per second",
                axisLabelUseCanvas: true,
                axisLabelFontSizePixels: 12,
                axisLabelFontFamily: 'Verdana, Arial',
                axisLabelPadding: 20,
            },
            yaxis: {
                axisLabel: "Median Latency in ms",
                axisLabelUseCanvas: true,
                axisLabelFontSizePixels: 12,
                axisLabelFontFamily: 'Verdana, Arial',
                axisLabelPadding: 20,
            },
            legend: { noColumns: 2,show: true, container: '#legendLatencyVsRequest' },
            selection: {
                mode: 'xy'
            },
            grid: {
                hoverable: true // IMPORTANT! this is needed for tooltip to work
            },
            tooltip: true,
            tooltipOpts: {
                content: "%s : Median Latency time at %x req/s was %y ms"
            },
            colors: ["#9ACD32", "#FF6347"]
        };
    },
    createGraph: function () {
        var data = this.data;
        var dataset = prepareData(data.result.series, $("#choicesLatencyVsRequest"));
        var options = this.getOptions();
        prepareOptions(options, data);
        $.plot($("#flotLatenciesVsRequest"), dataset, options);
        // setup overview
        $.plot($("#overviewLatenciesVsRequest"), dataset, prepareOverviewOptions(options));
    }
};

// Latencies vs Request
function refreshLatenciesVsRequest() {
        var infos = latenciesVsRequestInfos;
        prepareSeries(infos.data);
        if(isGraph($("#flotLatenciesVsRequest"))){
            infos.createGraph();
        }else{
            var choiceContainer = $("#choicesLatencyVsRequest");
            createLegend(choiceContainer, infos);
            infos.createGraph();
            setGraphZoomable("#flotLatenciesVsRequest", "#overviewLatenciesVsRequest");
            $('#footerLatenciesVsRequest .legendColorBox > div').each(function(i){
                $(this).clone().prependTo(choiceContainer.find("li").eq(i));
            });
        }
};

var hitsPerSecondInfos = {
        data: {"result": {"minY": 40.96666666666667, "minX": 1.79653206E12, "maxY": 982.5333333333333, "series": [{"data": [[1.79653218E12, 40.96666666666667], [1.79653206E12, 982.5333333333333], [1.79653212E12, 433.9166666666667]], "isOverall": false, "label": "hitsPerSecond", "isController": false}], "supportsControllersDiscrimination": false, "granularity": 60000, "maxX": 1.79653218E12, "title": "Hits Per Second"}},
        getOptions: function() {
            return {
                series: {
                    lines: {
                        show: true
                    },
                    points: {
                        show: true
                    }
                },
                xaxis: {
                    mode: "time",
                    timeformat: getTimeFormat(this.data.result.granularity),
                    axisLabel: getElapsedTimeLabel(this.data.result.granularity),
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                yaxis: {
                    axisLabel: "Number of hits / sec",
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20
                },
                legend: {
                    noColumns: 2,
                    show: true,
                    container: "#legendHitsPerSecond"
                },
                selection: {
                    mode : 'xy'
                },
                grid: {
                    hoverable: true // IMPORTANT! this is needed for tooltip to
                                    // work
                },
                tooltip: true,
                tooltipOpts: {
                    content: "%s at %x was %y.2 hits/sec"
                }
            };
        },
        createGraph: function createGraph() {
            var data = this.data;
            var dataset = prepareData(data.result.series, $("#choicesHitsPerSecond"));
            var options = this.getOptions();
            prepareOptions(options, data);
            $.plot($("#flotHitsPerSecond"), dataset, options);
            // setup overview
            $.plot($("#overviewHitsPerSecond"), dataset, prepareOverviewOptions(options));
        }
};

// Hits per second
function refreshHitsPerSecond(fixTimestamps) {
    var infos = hitsPerSecondInfos;
    prepareSeries(infos.data);
    if(fixTimestamps) {
        fixTimeStamps(infos.data.result.series, 28800000);
    }
    if (isGraph($("#flotHitsPerSecond"))){
        infos.createGraph();
    }else{
        var choiceContainer = $("#choicesHitsPerSecond");
        createLegend(choiceContainer, infos);
        infos.createGraph();
        setGraphZoomable("#flotHitsPerSecond", "#overviewHitsPerSecond");
        $('#footerHitsPerSecond .legendColorBox > div').each(function(i){
            $(this).clone().prependTo(choiceContainer.find("li").eq(i));
        });
    }
}

var codesPerSecondInfos = {
        data: {"result": {"minY": 0.016666666666666666, "minX": 1.79653206E12, "maxY": 977.6833333333333, "series": [{"data": [[1.79653218E12, 0.31666666666666665], [1.79653206E12, 977.6833333333333], [1.79653212E12, 214.41666666666666]], "isOverall": false, "label": "200", "isController": false}, {"data": [[1.79653218E12, 0.25], [1.79653206E12, 0.016666666666666666], [1.79653212E12, 6.366666666666666]], "isOverall": false, "label": "Non HTTP response code: java.net.SocketTimeoutException", "isController": false}, {"data": [[1.79653218E12, 42.25], [1.79653212E12, 129.78333333333333]], "isOverall": false, "label": "Non HTTP response code: org.apache.http.conn.HttpHostConnectException", "isController": false}, {"data": [[1.79653218E12, 1.4833333333333334], [1.79653206E12, 1.5], [1.79653212E12, 83.35]], "isOverall": false, "label": "Non HTTP response code: java.net.BindException", "isController": false}], "supportsControllersDiscrimination": false, "granularity": 60000, "maxX": 1.79653218E12, "title": "Codes Per Second"}},
        getOptions: function(){
            return {
                series: {
                    lines: {
                        show: true
                    },
                    points: {
                        show: true
                    }
                },
                xaxis: {
                    mode: "time",
                    timeformat: getTimeFormat(this.data.result.granularity),
                    axisLabel: getElapsedTimeLabel(this.data.result.granularity),
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                yaxis: {
                    axisLabel: "Number of responses / sec",
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                legend: {
                    noColumns: 2,
                    show: true,
                    container: "#legendCodesPerSecond"
                },
                selection: {
                    mode: 'xy'
                },
                grid: {
                    hoverable: true // IMPORTANT! this is needed for tooltip to
                                    // work
                },
                tooltip: true,
                tooltipOpts: {
                    content: "Number of Response Codes %s at %x was %y.2 responses / sec"
                }
            };
        },
    createGraph: function() {
        var data = this.data;
        var dataset = prepareData(data.result.series, $("#choicesCodesPerSecond"));
        var options = this.getOptions();
        prepareOptions(options, data);
        $.plot($("#flotCodesPerSecond"), dataset, options);
        // setup overview
        $.plot($("#overviewCodesPerSecond"), dataset, prepareOverviewOptions(options));
    }
};

// Codes per second
function refreshCodesPerSecond(fixTimestamps) {
    var infos = codesPerSecondInfos;
    prepareSeries(infos.data);
    if(fixTimestamps) {
        fixTimeStamps(infos.data.result.series, 28800000);
    }
    if(isGraph($("#flotCodesPerSecond"))){
        infos.createGraph();
    }else{
        var choiceContainer = $("#choicesCodesPerSecond");
        createLegend(choiceContainer, infos);
        infos.createGraph();
        setGraphZoomable("#flotCodesPerSecond", "#overviewCodesPerSecond");
        $('#footerCodesPerSecond .legendColorBox > div').each(function(i){
            $(this).clone().prependTo(choiceContainer.find("li").eq(i));
        });
    }
};

var transactionsPerSecondInfos = {
        data: {"result": {"minY": 0.31666666666666665, "minX": 1.79653206E12, "maxY": 917.05, "series": [{"data": [[1.79653218E12, 43.983333333333334], [1.79653206E12, 62.15], [1.79653212E12, 281.03333333333336]], "isOverall": false, "label": "POST /note/detail-failure", "isController": false}, {"data": [[1.79653218E12, 0.31666666666666665], [1.79653206E12, 917.05], [1.79653212E12, 152.88333333333333]], "isOverall": false, "label": "POST /note/detail-success", "isController": false}], "supportsControllersDiscrimination": true, "granularity": 60000, "maxX": 1.79653218E12, "title": "Transactions Per Second"}},
        getOptions: function(){
            return {
                series: {
                    lines: {
                        show: true
                    },
                    points: {
                        show: true
                    }
                },
                xaxis: {
                    mode: "time",
                    timeformat: getTimeFormat(this.data.result.granularity),
                    axisLabel: getElapsedTimeLabel(this.data.result.granularity),
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                yaxis: {
                    axisLabel: "Number of transactions / sec",
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20
                },
                legend: {
                    noColumns: 2,
                    show: true,
                    container: "#legendTransactionsPerSecond"
                },
                selection: {
                    mode: 'xy'
                },
                grid: {
                    hoverable: true // IMPORTANT! this is needed for tooltip to
                                    // work
                },
                tooltip: true,
                tooltipOpts: {
                    content: "%s at %x was %y transactions / sec"
                }
            };
        },
    createGraph: function () {
        var data = this.data;
        var dataset = prepareData(data.result.series, $("#choicesTransactionsPerSecond"));
        var options = this.getOptions();
        prepareOptions(options, data);
        $.plot($("#flotTransactionsPerSecond"), dataset, options);
        // setup overview
        $.plot($("#overviewTransactionsPerSecond"), dataset, prepareOverviewOptions(options));
    }
};

// Transactions per second
function refreshTransactionsPerSecond(fixTimestamps) {
    var infos = transactionsPerSecondInfos;
    prepareSeries(infos.data);
    if(infos.data.result.series.length == 0) {
        setEmptyGraph("#bodyTransactionsPerSecond");
        return;
    }
    if(fixTimestamps) {
        fixTimeStamps(infos.data.result.series, 28800000);
    }
    if(isGraph($("#flotTransactionsPerSecond"))){
        infos.createGraph();
    }else{
        var choiceContainer = $("#choicesTransactionsPerSecond");
        createLegend(choiceContainer, infos);
        infos.createGraph();
        setGraphZoomable("#flotTransactionsPerSecond", "#overviewTransactionsPerSecond");
        $('#footerTransactionsPerSecond .legendColorBox > div').each(function(i){
            $(this).clone().prependTo(choiceContainer.find("li").eq(i));
        });
    }
};

var totalTPSInfos = {
        data: {"result": {"minY": 0.31666666666666665, "minX": 1.79653206E12, "maxY": 917.05, "series": [{"data": [[1.79653218E12, 0.31666666666666665], [1.79653206E12, 917.05], [1.79653212E12, 152.88333333333333]], "isOverall": false, "label": "Transaction-success", "isController": false}, {"data": [[1.79653218E12, 43.983333333333334], [1.79653206E12, 62.15], [1.79653212E12, 281.03333333333336]], "isOverall": false, "label": "Transaction-failure", "isController": false}], "supportsControllersDiscrimination": true, "granularity": 60000, "maxX": 1.79653218E12, "title": "Total Transactions Per Second"}},
        getOptions: function(){
            return {
                series: {
                    lines: {
                        show: true
                    },
                    points: {
                        show: true
                    }
                },
                xaxis: {
                    mode: "time",
                    timeformat: getTimeFormat(this.data.result.granularity),
                    axisLabel: getElapsedTimeLabel(this.data.result.granularity),
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                yaxis: {
                    axisLabel: "Number of transactions / sec",
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20
                },
                legend: {
                    noColumns: 2,
                    show: true,
                    container: "#legendTotalTPS"
                },
                selection: {
                    mode: 'xy'
                },
                grid: {
                    hoverable: true // IMPORTANT! this is needed for tooltip to
                                    // work
                },
                tooltip: true,
                tooltipOpts: {
                    content: "%s at %x was %y transactions / sec"
                },
                colors: ["#9ACD32", "#FF6347"]
            };
        },
    createGraph: function () {
        var data = this.data;
        var dataset = prepareData(data.result.series, $("#choicesTotalTPS"));
        var options = this.getOptions();
        prepareOptions(options, data);
        $.plot($("#flotTotalTPS"), dataset, options);
        // setup overview
        $.plot($("#overviewTotalTPS"), dataset, prepareOverviewOptions(options));
    }
};

// Total Transactions per second
function refreshTotalTPS(fixTimestamps) {
    var infos = totalTPSInfos;
    // We want to ignore seriesFilter
    prepareSeries(infos.data, false, true);
    if(fixTimestamps) {
        fixTimeStamps(infos.data.result.series, 28800000);
    }
    if(isGraph($("#flotTotalTPS"))){
        infos.createGraph();
    }else{
        var choiceContainer = $("#choicesTotalTPS");
        createLegend(choiceContainer, infos);
        infos.createGraph();
        setGraphZoomable("#flotTotalTPS", "#overviewTotalTPS");
        $('#footerTotalTPS .legendColorBox > div').each(function(i){
            $(this).clone().prependTo(choiceContainer.find("li").eq(i));
        });
    }
};

// Collapse the graph matching the specified DOM element depending the collapsed
// status
function collapse(elem, collapsed){
    if(collapsed){
        $(elem).parent().find(".fa-chevron-up").removeClass("fa-chevron-up").addClass("fa-chevron-down");
    } else {
        $(elem).parent().find(".fa-chevron-down").removeClass("fa-chevron-down").addClass("fa-chevron-up");
        if (elem.id == "bodyBytesThroughputOverTime") {
            if (isGraph($(elem).find('.flot-chart-content')) == false) {
                refreshBytesThroughputOverTime(true);
            }
            document.location.href="#bytesThroughputOverTime";
        } else if (elem.id == "bodyLatenciesOverTime") {
            if (isGraph($(elem).find('.flot-chart-content')) == false) {
                refreshLatenciesOverTime(true);
            }
            document.location.href="#latenciesOverTime";
        } else if (elem.id == "bodyCustomGraph") {
            if (isGraph($(elem).find('.flot-chart-content')) == false) {
                refreshCustomGraph(true);
            }
            document.location.href="#responseCustomGraph";
        } else if (elem.id == "bodyConnectTimeOverTime") {
            if (isGraph($(elem).find('.flot-chart-content')) == false) {
                refreshConnectTimeOverTime(true);
            }
            document.location.href="#connectTimeOverTime";
        } else if (elem.id == "bodyResponseTimePercentilesOverTime") {
            if (isGraph($(elem).find('.flot-chart-content')) == false) {
                refreshResponseTimePercentilesOverTime(true);
            }
            document.location.href="#responseTimePercentilesOverTime";
        } else if (elem.id == "bodyResponseTimeDistribution") {
            if (isGraph($(elem).find('.flot-chart-content')) == false) {
                refreshResponseTimeDistribution();
            }
            document.location.href="#responseTimeDistribution" ;
        } else if (elem.id == "bodySyntheticResponseTimeDistribution") {
            if (isGraph($(elem).find('.flot-chart-content')) == false) {
                refreshSyntheticResponseTimeDistribution();
            }
            document.location.href="#syntheticResponseTimeDistribution" ;
        } else if (elem.id == "bodyActiveThreadsOverTime") {
            if (isGraph($(elem).find('.flot-chart-content')) == false) {
                refreshActiveThreadsOverTime(true);
            }
            document.location.href="#activeThreadsOverTime";
        } else if (elem.id == "bodyTimeVsThreads") {
            if (isGraph($(elem).find('.flot-chart-content')) == false) {
                refreshTimeVsThreads();
            }
            document.location.href="#timeVsThreads" ;
        } else if (elem.id == "bodyCodesPerSecond") {
            if (isGraph($(elem).find('.flot-chart-content')) == false) {
                refreshCodesPerSecond(true);
            }
            document.location.href="#codesPerSecond";
        } else if (elem.id == "bodyTransactionsPerSecond") {
            if (isGraph($(elem).find('.flot-chart-content')) == false) {
                refreshTransactionsPerSecond(true);
            }
            document.location.href="#transactionsPerSecond";
        } else if (elem.id == "bodyTotalTPS") {
            if (isGraph($(elem).find('.flot-chart-content')) == false) {
                refreshTotalTPS(true);
            }
            document.location.href="#totalTPS";
        } else if (elem.id == "bodyResponseTimeVsRequest") {
            if (isGraph($(elem).find('.flot-chart-content')) == false) {
                refreshResponseTimeVsRequest();
            }
            document.location.href="#responseTimeVsRequest";
        } else if (elem.id == "bodyLatenciesVsRequest") {
            if (isGraph($(elem).find('.flot-chart-content')) == false) {
                refreshLatenciesVsRequest();
            }
            document.location.href="#latencyVsRequest";
        }
    }
}

/*
 * Activates or deactivates all series of the specified graph (represented by id parameter)
 * depending on checked argument.
 */
function toggleAll(id, checked){
    var placeholder = document.getElementById(id);

    var cases = $(placeholder).find(':checkbox');
    cases.prop('checked', checked);
    $(cases).parent().children().children().toggleClass("legend-disabled", !checked);

    var choiceContainer;
    if ( id == "choicesBytesThroughputOverTime"){
        choiceContainer = $("#choicesBytesThroughputOverTime");
        refreshBytesThroughputOverTime(false);
    } else if(id == "choicesResponseTimesOverTime"){
        choiceContainer = $("#choicesResponseTimesOverTime");
        refreshResponseTimeOverTime(false);
    }else if(id == "choicesResponseCustomGraph"){
        choiceContainer = $("#choicesResponseCustomGraph");
        refreshCustomGraph(false);
    } else if ( id == "choicesLatenciesOverTime"){
        choiceContainer = $("#choicesLatenciesOverTime");
        refreshLatenciesOverTime(false);
    } else if ( id == "choicesConnectTimeOverTime"){
        choiceContainer = $("#choicesConnectTimeOverTime");
        refreshConnectTimeOverTime(false);
    } else if ( id == "choicesResponseTimePercentilesOverTime"){
        choiceContainer = $("#choicesResponseTimePercentilesOverTime");
        refreshResponseTimePercentilesOverTime(false);
    } else if ( id == "choicesResponseTimePercentiles"){
        choiceContainer = $("#choicesResponseTimePercentiles");
        refreshResponseTimePercentiles();
    } else if(id == "choicesActiveThreadsOverTime"){
        choiceContainer = $("#choicesActiveThreadsOverTime");
        refreshActiveThreadsOverTime(false);
    } else if ( id == "choicesTimeVsThreads"){
        choiceContainer = $("#choicesTimeVsThreads");
        refreshTimeVsThreads();
    } else if ( id == "choicesSyntheticResponseTimeDistribution"){
        choiceContainer = $("#choicesSyntheticResponseTimeDistribution");
        refreshSyntheticResponseTimeDistribution();
    } else if ( id == "choicesResponseTimeDistribution"){
        choiceContainer = $("#choicesResponseTimeDistribution");
        refreshResponseTimeDistribution();
    } else if ( id == "choicesHitsPerSecond"){
        choiceContainer = $("#choicesHitsPerSecond");
        refreshHitsPerSecond(false);
    } else if(id == "choicesCodesPerSecond"){
        choiceContainer = $("#choicesCodesPerSecond");
        refreshCodesPerSecond(false);
    } else if ( id == "choicesTransactionsPerSecond"){
        choiceContainer = $("#choicesTransactionsPerSecond");
        refreshTransactionsPerSecond(false);
    } else if ( id == "choicesTotalTPS"){
        choiceContainer = $("#choicesTotalTPS");
        refreshTotalTPS(false);
    } else if ( id == "choicesResponseTimeVsRequest"){
        choiceContainer = $("#choicesResponseTimeVsRequest");
        refreshResponseTimeVsRequest();
    } else if ( id == "choicesLatencyVsRequest"){
        choiceContainer = $("#choicesLatencyVsRequest");
        refreshLatenciesVsRequest();
    }
    var color = checked ? "black" : "#818181";
    if(choiceContainer != null) {
        choiceContainer.find("label").each(function(){
            this.style.color = color;
        });
    }
}

